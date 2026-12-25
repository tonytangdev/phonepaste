package io.github.tonytangdev.phonepaste

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.tonytangdev.phonepaste.screens.CompareScreen
import io.github.tonytangdev.phonepaste.screens.ConnectingScreen
import io.github.tonytangdev.phonepaste.screens.LookingScreen
import io.github.tonytangdev.phonepaste.screens.RemovingScreen
import io.github.tonytangdev.phonepaste.screens.SendingScreen
import io.github.tonytangdev.phonepaste.screens.WaitingScreen
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import kotlin.concurrent.thread

/** The app itself: pair with computers, and send them the clipboard. */
class SettingsActivity : ComponentActivity() {
    private sealed interface Stage {
        data class Looking(val problem: String? = null) : Stage

        data object Connecting : Stage

        data class Comparing(val pairing: Pairing, val step: PairingStep.Compare) : Stage

        data class Waiting(val computer: String) : Stage

        data class Paired(
            val computers: PairedComputers,
            val usual: PairedComputer,
            val isSending: Boolean = false,
            val delivery: Delivery? = null,
        ) : Stage

        data class Removing(val computer: PairedComputer) : Stage
    }

    private var stage by mutableStateOf<Stage>(Stage.Looking())
    private val listening = ListeningSwitch(this)
    private var typed by mutableStateOf<String?>(null)
    private val inSight = ComputersInSight(this)

    /** The computer whose pairing no longer works, while its person pairs again. */
    private var pairingAgain: Fingerprint? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        listening.start()
        lifecycle.addObserver(listening)
        // Only the first time: the person may have chosen another since.
        if (savedInstanceState == null &&
            intent.action == ACTION_CHOOSE
        ) {
            Settings(this).choose(intent.getStringExtra(EXTRA_COMPUTER))
        }
        if (intent.action == ACTION_PAIR) {
            pairingAgain = intent.getStringExtra(EXTRA_COMPUTER)?.let(::Fingerprint)
            lookForComputers()
        } else {
            goHome()
        }
        setContent {
            Screen()
            val isAside = stage is Stage.Looking || stage is Stage.Removing
            BackHandler(enabled = isAside && isPaired, onBack = ::goHome)
        }
    }

    /** Looking may have ended while its person was setting the computer up. */
    override fun onRestart() {
        super.onRestart()
        (stage as? Stage.Looking)?.let { lookForComputers(it.problem) }
    }

    override fun onDestroy() {
        inSight.stop()
        super.onDestroy()
    }

    @Composable
    private fun Screen() = when (val now = stage) {
        is Stage.Looking -> LookingScreen(
            computers = inSight.names,
            problem = now.problem,
            onPick = { name -> inSight.addressOf(name)?.let { address -> pairWith { address } } },
            typed = typed,
            onType = { typed = it },
            onConnect = {
                val name = typed.orEmpty()
                if (name.isNotEmpty()) pairWith { tailnetAddress(name) { InetAddress.getAllByName(it).toList() } }
            },
            onSendLink = ::sendDownloadLink,
            onCancel = if (isPaired) ::goHome else null,
        )

        Stage.Connecting -> ConnectingScreen()

        is Stage.Comparing -> CompareScreen(
            computer = now.step.computer,
            code = now.step.code,
            onSame = {
                stage = Stage.Waiting(now.step.computer)
                thread { follow(now.pairing, now.pairing.confirm()) }
            },
            onDifferent = { lookForComputers(PairingStep.DifferentCodes.reason) },
        )

        is Stage.Waiting -> WaitingScreen(now.computer)

        is Stage.Paired -> Home(now)

        is Stage.Removing -> RemovingScreen(
            computer = now.computer.name,
            onRemove = {
                Settings(this).run { computers = computers.removing(now.computer) }
                // Without any computer left there is nobody to be found by.
                ReceiveService.start(this)
                goHome()
            },
            onKeep = ::goHome,
        )
    }

    @Composable
    private fun Home(now: Stage.Paired) = SendingScreen(
        computers = now.computers,
        isSending = now.isSending,
        delivery = now.delivery,
        isListening = listening.isOn,
        onListen = listening::turn,
        onSendClipboard = { send(now, clipboardText()) },
        onTest = { send(now, "Hello from PhonePaste") },
        onChoose = { computer ->
            Settings(this).choose(computer.fingerprint.hex)
            goHome()
        },
        onAdd = { lookForComputers() },
        onRemove = { stage = Stage.Removing(now.usual) },
        onPairAgain = {
            pairingAgain = now.usual.fingerprint
            lookForComputers()
        },
    )

    private val isPaired: Boolean
        get() = Settings(this).computers.usual != null

    private fun goHome() {
        val computers = Settings(this).computers
        pairingAgain = null
        val usual = computers.usual ?: return lookForComputers()
        inSight.stop()
        typed = null
        stage = Stage.Paired(computers, usual)
    }

    private fun lookForComputers(problem: String? = null) {
        stage = Stage.Looking(problem)
        inSight.look()
    }

    /** [find] may look a name up, so it is called off the main thread. */
    private fun pairWith(find: () -> InetSocketAddress?) {
        inSight.stop()
        stage = Stage.Connecting
        thread {
            val address = find()
            if (address == null) {
                runOnUiThread { lookForComputers(getString(R.string.pair_not_found)) }
                return@thread
            }
            val encryption = Settings(this).encryption
            val pairing = Pairing(
                encryption,
                address,
                Settings(this).me(encryption, DiscoveryService(this)),
                random = { ByteArray(SECRET_BYTES).also(SecureRandom()::nextBytes) },
                pause = { Thread.sleep(BETWEEN_QUESTIONS_MILLIS) },
            )
            follow(pairing, pairing.begin())
        }
    }

    private fun follow(pairing: Pairing, step: PairingStep) {
        if (step is PairingStep.Paired) {
            Settings(this).run {
                computers = computers.adding(step.computer, insteadOf = pairingAgain)
                val whereabouts = whereaboutsOf(step.computer.fingerprint)
                whereabouts.lastAddress = step.lastAddress
                whereabouts.tailscaleAddress = step.tailscale
            }
            // Now that there is a computer, it has to be able to find this phone.
            ReceiveService.start(this)
        }
        runOnUiThread {
            when (step) {
                is PairingStep.Failed -> lookForComputers(step.reason)
                is PairingStep.Paired -> goHome()
                is PairingStep.Compare -> stage = Stage.Comparing(pairing, step)
            }
        }
    }

    private fun send(from: Stage.Paired, content: String) {
        val sending = from.copy(isSending = true, delivery = null)
        stage = sending
        thread {
            val delivery = sendVisibly {
                sendToComputer(from.usual, content, Settings(this).encryption, DiscoveryService(this, from.usual))
            }
            runOnUiThread {
                // Not over what the person has gone on to meanwhile.
                if (stage === sending) stage = sending.copy(isSending = false, delivery = delivery)
            }
        }
    }

    companion object {
        private const val ACTION_PAIR = "io.github.tonytangdev.phonepaste.action.PAIR"
        private const val ACTION_CHOOSE = "io.github.tonytangdev.phonepaste.action.CHOOSE"
        private const val EXTRA_COMPUTER = "io.github.tonytangdev.phonepaste.extra.COMPUTER"
        private const val SECRET_BYTES = 32
        private const val BETWEEN_QUESTIONS_MILLIS = 1000L

        /** Opens the app ready to send to [computer]. */
        fun chooseIntent(context: Context, computer: PairedComputer): Intent =
            Intent(context, SettingsActivity::class.java)
                .setAction(ACTION_CHOOSE)
                .putExtra(EXTRA_COMPUTER, computer.fingerprint.hex)

        /** Opens the app where it looks for a computer, which takes the place of [insteadOf]. */
        fun pairIntent(context: Context, insteadOf: PairedComputer?): Intent =
            Intent(context, SettingsActivity::class.java)
                .setAction(ACTION_PAIR)
                .putExtra(EXTRA_COMPUTER, insteadOf?.fingerprint?.hex)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

/** Where to get PhonePaste, for the computer that does not have it yet. */
internal fun Context.sendDownloadLink() {
    val link = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "https://${getString(R.string.pair_download)}/")
    val chooser = Intent.createChooser(link, getString(R.string.pair_send_link))
        // This app would send it to the computer that is not there yet.
        .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, SendActivity::class.java)))
    startActivity(chooser)
}

internal fun Activity.askToShowNotifications() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
    }
}
