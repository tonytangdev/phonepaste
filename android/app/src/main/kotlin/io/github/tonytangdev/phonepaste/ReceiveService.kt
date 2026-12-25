package io.github.tonytangdev.phonepaste

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PersistableBundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

/**
 * Keeps the phone listening for its computers. Android only lets an app stay
 * reachable in the background while it shows a permanent notification, which
 * is why this is a foreground service.
 */
class ReceiveService :
    Service(),
    Phone {
    private val mainThread = Handler(Looper.getMainLooper())
    private val arrivalIds = AtomicInteger(FIRST_ARRIVAL_ID)

    @Volatile private var listening: SSLServerSocket? = null

    @Volatile private var hasEnded = false
    private var presence: AutoCloseable? = null

    override fun onCreate() {
        super.onCreate()
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(
                LISTENING_CHANNEL,
                getString(R.string.channel_listening),
                NotificationManager.IMPORTANCE_MIN,
            ),
        )
        notifications.createNotificationChannel(
            NotificationChannel(
                ARRIVALS_CHANNEL,
                getString(R.string.from_your_computer),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )

        val listeningNotice = Notification.Builder(this, LISTENING_CHANNEL)
            .setSmallIcon(R.drawable.ic_phonepaste)
            .setColor(getColor(R.color.brand))
            .setContentTitle(getString(R.string.listening_for_your_computer))
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(LISTENING_ID, listeningNotice, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(LISTENING_ID, listeningNotice)
        }

        thread(name = "phonepaste-listener") {
            try {
                val socket = Settings(this).encryption.listen(DEVICE_PORT)
                listening = socket
                // Turned off before there was anything to close.
                if (hasEnded) socket.close()
                Receiver(this, { DiscoveryService(this, it) }) { Settings(this).computers }.serve(socket)
            } catch (_: IOException) {
                // The port is taken; nothing can arrive, so stop pretending to listen.
                stopSelf()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val settings = Settings(this)
        if (!settings.isListening) {
            // Only this start: turning it on again meanwhile has sent another.
            stopSelf(startId)
            return START_NOT_STICKY
        }
        // Only a paired phone has a computer that looks for it.
        if (settings.computers.all.isEmpty()) {
            presence?.close()
            presence = null
        } else if (presence == null) {
            val discovery = DiscoveryService(this)
            presence = discovery.announce(settings.me(settings.encryption, discovery).identifier)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        hasEnded = true
        presence?.close()
        listening?.close()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun copy(text: String, from: PairedComputer): Boolean {
        val clip = ClipData.newPlainText(getString(R.string.from_your_computer), text).apply {
            // Often a password or a code: keep it out of the clipboard preview.
            description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, true) }
        }
        val copying = FutureTask {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
        }
        mainThread.post(copying)
        try {
            copying.get(COPY_PATIENCE_MILLIS, TimeUnit.MILLISECONDS)
        } catch (_: ExecutionException) {
            // Android refuses some texts, such as one too large to hand over.
            return false
        } catch (_: TimeoutException) {
            copying.cancel(false)
            return false
        }
        announce(
            Notification.Builder(this, ARRIVALS_CHANNEL)
                .setContentTitle(getString(R.string.copied_from, from.name))
                .setTimeoutAfter(COPIED_NOTICE_MILLIS),
        )
        return true
    }

    override fun offerLink(link: WebLink, from: PairedComputer): Boolean {
        // Without its notification the link would be lost without a word.
        if (!getSystemService(NotificationManager::class.java).areNotificationsEnabled()) return false
        val open = PendingIntent.getActivity(
            this,
            arrivalIds.get(),
            Intent(
                Intent.ACTION_VIEW,
                link.address.toUri().normalizeScheme(),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        announce(
            Notification.Builder(this, ARRIVALS_CHANNEL)
                .setContentTitle(getString(R.string.link_from, from.name))
                .setContentText(link.site)
                .setContentIntent(open)
                .setAutoCancel(true),
        )
        return true
    }

    private fun announce(notice: Notification.Builder) {
        getSystemService(NotificationManager::class.java)
            .notify(
                arrivalIds.getAndIncrement(),
                notice.setSmallIcon(R.drawable.ic_phonepaste).setColor(getColor(R.color.brand)).build(),
            )
    }

    companion object {
        private const val LISTENING_CHANNEL = "listening"
        private const val ARRIVALS_CHANNEL = "arrivals"
        private const val LISTENING_ID = 1
        private const val FIRST_ARRIVAL_ID = 100

        /** Shorter than the computer waits for the reply. */
        private const val COPY_PATIENCE_MILLIS = 2000L
        private const val COPIED_NOTICE_MILLIS = 4000L
        private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

        /**
         * Safe to call when already listening, which is how it hears that computers came or went.
         * Does nothing while the person has turned listening off.
         */
        fun start(context: Context) {
            if (!Settings(context).isListening) return
            context.startForegroundService(Intent(context, ReceiveService::class.java))
        }

        /**
         * Has the service see for itself that listening is off. Stopping it from
         * here crashes the app when Android has not finished starting it.
         */
        fun stop(context: Context) {
            context.startService(Intent(context, ReceiveService::class.java))
        }
    }
}

/** Whether the phone listens, as the person sees and changes it in [activity]. */
class ListeningSwitch(private val activity: Activity) : DefaultLifecycleObserver {
    // Only once the activity exists can the settings be read.
    private var changedTo by mutableStateOf<Boolean?>(null)
    val isOn: Boolean
        get() = changedTo ?: Settings(activity).isListening

    fun turn(on: Boolean) {
        Settings(activity).isListening = on
        changedTo = on
        if (on) start() else ReceiveService.stop(activity)
        tellComputers()
    }

    /** Receiving from a computer shows notifications, and needs the listener running. */
    fun start() {
        if (!isOn) return
        activity.askToShowNotifications()
        ReceiveService.start(activity)
    }

    /** A computer may have been out of reach when this last changed. */
    override fun onStart(owner: LifecycleOwner) = tellComputers()

    private fun tellComputers() {
        val context = activity.applicationContext
        val settings = Settings(context)
        for (computer in settings.computers.all) {
            thread { tellWhetherListening(computer, settings.encryption, DiscoveryService(context, computer)) }
        }
    }
}
