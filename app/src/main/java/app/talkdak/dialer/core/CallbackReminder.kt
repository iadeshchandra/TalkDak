package app.talkdak.dialer.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.talkdak.dialer.MainActivity

/** Inexact local alarm (no exact-alarm permission): callback reminder.
 *  One alarm per log entry (number + entry time), so two reminders for
 *  the same number never overwrite or cancel each other. Returns false
 *  when notifications are off, so the UI can warn instead of faking. */
object CallbackReminder {
    private const val CHANNEL = "talkdak_callback"

    fun schedule(context: Context, number: String, entryAtMs: Long, atMs: Long): Boolean {
        if (atMs <= System.currentTimeMillis()) return false
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val set = runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs,
                pending(context, number, entryAtMs)); true
        }.getOrDefault(false)
        return set && notificationsAllowed(context)
    }

    fun cancel(context: Context, number: String, entryAtMs: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching { am.cancel(pending(context, number, entryAtMs)) }
    }

    fun notificationsAllowed(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && !nm.areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestCode(number: String, entryAtMs: Long): Int =
        ("$number@$entryAtMs").hashCode()

    private fun pending(context: Context, number: String, entryAtMs: Long): PendingIntent {
        val intent = Intent(context, CallbackReceiver::class.java)
            .putExtra("number", number).putExtra("entryAtMs", entryAtMs)
        return PendingIntent.getBroadcast(context, requestCode(number, entryAtMs), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun notifyNow(context: Context, number: String, entryAtMs: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL,
            "Callback reminders / কলব্যাক মনে করিয়ে দেওয়া",
            NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, requestCode(number, entryAtMs),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.sym_call_outgoing)
            .setContentTitle("Call back $number / কলব্যাক করুন")
            .setContentText("Your TalkDak callback reminder / TalkDak কলব্যাক রিমাইন্ডার")
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(requestCode(number, entryAtMs), n) }
    }
}

class CallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CallbackReminder.notifyNow(context,
            intent.getStringExtra("number") ?: return,
            intent.getLongExtra("entryAtMs", 0L))
    }
}
