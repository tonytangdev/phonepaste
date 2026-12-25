package io.github.tonytangdev.phonepaste

import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/** Where one paired computer is on the network. */
interface Neighbourhood : Tailnet {
    /** Whether there is a local network to look on, rather than mobile data only. */
    val isOnLocalNetwork: Boolean

    /** Where the computer was last on the Wi-Fi, which is quicker to try than to search. */
    var lastAddress: InetSocketAddress?

    /** Whether the person lets this phone listen for the computer at the moment. */
    val isListening: Boolean

    /** Searches the Wi-Fi for [patienceMillis] at most; null when nothing answers to [identifier]. */
    fun find(identifier: String, patienceMillis: Int): InetSocketAddress?
}

/** Less than usual: on somebody else's Wi-Fi this is all spent before Tailscale is tried. */
private const val LAST_ADDRESS_BEFORE_TAILSCALE_MILLIS = 1000
private const val SEARCH_BEFORE_TAILSCALE_MILLIS = 2000

/**
 * Sends a link or a piece of text to [computer], on the Wi-Fi or else over Tailscale.
 * Blocks for a few seconds at most; call it off the main thread.
 */
fun sendToComputer(
    computer: PairedComputer?,
    content: String,
    encryption: Encryption,
    neighbourhood: Neighbourhood,
): Delivery {
    if (computer == null) return Delivery.Failed(Problem.NOT_PAIRED)
    if (content.isBlank()) return Delivery.Failed(Problem.NOTHING_TO_SEND)

    val parcel = Parcel(computer, "/send", content, encryption, neighbourhood)
    return when (val attempt = parcel.deliverByAnyRoute()) {
        is Sent -> deliveryFor(attempt.reply)
        SomeoneElse -> Delivery.Failed(Problem.SOMEONE_ELSE)
        OutOfReach -> Delivery.Failed(Problem.OUT_OF_REACH)
    }
}

private val telling = ConcurrentHashMap<Fingerprint, Any>()

/**
 * Tells [computer] whether this phone listens, so that it sends nothing for nothing.
 * One that cannot be told now hears it with the next send. Blocks as [sendToComputer] does.
 */
fun tellWhetherListening(computer: PairedComputer, encryption: Encryption, neighbourhood: Neighbourhood) {
    // One at a time, each saying what is so by then: the last choice has to arrive last.
    // A computer that is off only holds up what it is told itself.
    synchronized(telling.computeIfAbsent(computer.fingerprint) { Any() }) {
        Parcel(computer, "/listening", "", encryption, neighbourhood).deliverByAnyRoute()
    }
}

private fun deliveryFor(reply: Reply?): Delivery = when (reply?.status) {
    null -> Delivery.Failed(Problem.CUT_OFF)
    HttpURLConnection.HTTP_OK -> if (reply.line(0) == "opened") Delivery.Opened else Delivery.Copied
    HttpURLConnection.HTTP_FORBIDDEN -> Delivery.Failed(Problem.FORGOTTEN)
    else -> Delivery.Failed(Problem.UNUSABLE)
}

private class Route(val kind: Kind, val address: InetSocketAddress, val patienceMillis: Int = PATIENCE_MILLIS) {
    enum class Kind { LAST_ADDRESS, FOUND, TAILSCALE }
}

/** The first two mean that nothing has left the phone, so it may be tried elsewhere. */
private sealed interface Attempt

private data object OutOfReach : Attempt

private data object SomeoneElse : Attempt

/**
 * The content may have arrived, so it is never sent again: a link would open
 * twice. Without a [reply] the connection broke.
 */
private class Sent(val reply: Reply?) : Attempt

private class Parcel(
    private val computer: PairedComputer,
    private val path: String,
    private val content: String,
    private val encryption: Encryption,
    private val neighbourhood: Neighbourhood,
) {
    fun deliverByAnyRoute(): Attempt {
        var problem: Attempt = OutOfReach
        for (route in routes()) {
            when (val attempt = deliver(route)) {
                is Sent -> {
                    if (route.kind != Route.Kind.TAILSCALE) neighbourhood.lastAddress = route.address
                    neighbourhood.hear(attempt.reply?.tailscale)
                    return attempt
                }

                // Someone else at the last address only means that addresses have moved on.
                SomeoneElse -> if (route.kind != Route.Kind.LAST_ADDRESS) problem = SomeoneElse

                OutOfReach -> Unit
            }
        }
        return problem
    }

    /** Each is looked for only when the one before did not work, since searching takes time. */
    private fun routes() = sequence {
        val tailscale = neighbourhood.computersAddress
        val hasTailscale = tailscale != null
        if (!hasTailscale || neighbourhood.isOnLocalNetwork) {
            neighbourhood.lastAddress?.let {
                val patience = if (hasTailscale) LAST_ADDRESS_BEFORE_TAILSCALE_MILLIS else PATIENCE_MILLIS
                yield(Route(Route.Kind.LAST_ADDRESS, it, patience))
            }
            val patience = if (hasTailscale) SEARCH_BEFORE_TAILSCALE_MILLIS else PATIENCE_MILLIS
            neighbourhood.find(computer.identifier, patience)?.let { yield(Route(Route.Kind.FOUND, it)) }
        }
        tailscale?.let { yield(Route(Route.Kind.TAILSCALE, it)) }
    }

    private fun deliver(route: Route): Attempt {
        val connection = try {
            encryption.connect(route.address, route.patienceMillis)
        } catch (_: IOException) {
            return OutOfReach
        }
        return connection.use {
            if (it.peer != computer.fingerprint) return SomeoneElse
            try {
                Sent(it.post(path, content, neighbourhood.ownAddress, neighbourhood.isListening))
            } catch (_: IOException) {
                Sent(reply = null)
            }
        }
    }
}
