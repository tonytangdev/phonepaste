package io.github.tonytangdev.phonepaste

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.tonytangdev.phonepaste.screens.SendCard
import kotlinx.coroutines.delay
import kotlin.concurrent.thread

/**
 * Sends one thing to a computer, says what happened on a card, and disappears.
 *
 * Started from the share sheet with the shared text, or from the Quick
 * Settings tile to send the clipboard. With several computers it asks which
 * one, unless that was picked in the share sheet already.
 */
class SendActivity : ComponentActivity() {
    private var sent = false
    private var isAsking = false
    private var target by mutableStateOf<PairedComputer?>(null)
    private var delivery by mutableStateOf<Delivery?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val computers = Settings(this).computers
        // A computer in the share sheet may have been removed since: then this is null, too.
        val picked = intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID)?.let(::Fingerprint)
        target = computers.withoutAsking(picked)
        isAsking = target == null && computers.usual != null
        setContent {
            SendCard(computers.toPickFrom, target, delivery, onPick = ::sendTo, onPair = ::pair, onDone = ::finish)
            LaunchedEffect(delivery) {
                // A failure stays until it is dismissed: it says what to do about it.
                if (delivery == null || delivery is Delivery.Failed) return@LaunchedEffect
                delay(TIME_TO_READ_MILLIS)
                finish()
            }
        }
        if (intent.action == Intent.ACTION_SEND && !isAsking) send()
        // Otherwise the clipboard is wanted, which Android only lets an app
        // read once its window has focus: see onWindowFocusChanged.
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && intent.action == ACTION_SEND_CLIPBOARD && !isAsking) send()
    }

    private fun sendTo(computer: PairedComputer) {
        if (!isAsking) return
        target = computer
        isAsking = false
        send()
    }

    private fun send() {
        if (sent) return
        sent = true
        val shared = intent.action == Intent.ACTION_SEND
        val content = if (shared) intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty() else clipboardText()
        val computer = target
        val appContext = applicationContext
        thread {
            val outcome = sendVisibly {
                val neighbourhood = DiscoveryService(appContext, computer)
                sendToComputer(computer, content, Settings(appContext).encryption, neighbourhood)
            }
            runOnUiThread {
                delivery = outcome
                // Whoever put the card away early still has to know how it went.
                if (isFinishing || isDestroyed) Toast.makeText(appContext, outcome.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pair() {
        startActivity(SettingsActivity.pairIntent(this, insteadOf = target))
        finish()
    }

    companion object {
        const val ACTION_SEND_CLIPBOARD = "io.github.tonytangdev.phonepaste.action.SEND_CLIPBOARD"
        private const val TIME_TO_READ_MILLIS = 1600L

        fun clipboardIntent(context: Context): Intent = Intent(context, SendActivity::class.java)
            .setAction(ACTION_SEND_CLIPBOARD)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

/**
 * Takes long enough for the person to see it. A computer nearby answers before
 * anybody could see that something was sent.
 */
internal fun sendVisibly(send: () -> Delivery): Delivery {
    val start = SystemClock.elapsedRealtime()
    val delivery = send()
    val rest = LEAST_JOURNEY_MILLIS - (SystemClock.elapsedRealtime() - start)
    if (rest > 0) Thread.sleep(rest)
    return delivery
}

private const val LEAST_JOURNEY_MILLIS = 800L

/** Works only while the window has focus. */
internal fun Activity.clipboardText(): String {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
    return item?.coerceToText(this)?.toString().orEmpty()
}
