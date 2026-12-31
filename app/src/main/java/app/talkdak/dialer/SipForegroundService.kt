package app.talkdak.dialer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Keeps the SIP registration alive with the screen off / app swiped
 *  away, so incoming calls can ring. This is the honest no-custody
 *  route: no push server holds credentials, the phone itself stays
 *  registered, and the user sees exactly why (ongoing notification).
 *  Started only when at least one SIP account exists. */
class SipForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = intent?.getStringExtra(EXTRA_LABEL) ?: "SIP account"
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL, "TalkDak ready / TalkDak প্রস্তুত",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps your SIP account registered so calls ring"
                setShowBadge(false)
            })
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("TalkDak ready / কল ধরতে প্রস্তুত")
            .setContentText(label)
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setShowWhen(false)
            .build()
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
            } else {
                startForeground(ID, notification)
            }
        }.onFailure { stopSelf() }
        // If the system kills us, come back: registration is the product.
        return START_STICKY
    }

    companion object {
        private const val CHANNEL = "sip_ready"
        private const val ID = 1002
        private const val EXTRA_LABEL = "label"

        fun start(context: Context, label: String) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, SipForegroundService::class.java)
                        .putExtra(EXTRA_LABEL, label))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, SipForegroundService::class.java))
            }
        }
    }
}
