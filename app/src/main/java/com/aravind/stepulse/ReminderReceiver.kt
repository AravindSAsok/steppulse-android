package com.aravind.stepulse

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return

        // Schedule first so a notification/vibrator failure cannot end the series.
        try {
            AlarmScheduler.scheduleNext(context)
            prefs.edit().remove(KEY_LAST_ERROR).apply()
        } catch (_: SecurityException) {
            prefs.edit().putString(KEY_LAST_ERROR, "Exact alarm permission was revoked").apply()
        }

        try {
            // Scheduled reminders run in the background. Let NotificationManager
            // deliver vibration through the notification channel instead of
            // relying on a direct Vibrator call from this receiver.
            showNotification(context)
        } catch (_: RuntimeException) {
            prefs.edit().putString(KEY_LAST_ERROR, "Notifications are blocked").apply()
        }
    }

    fun testNow(context: Context) {
        // Use the same notification + channel vibration path as a scheduled
        // reminder, so this test validates the actual alert configuration.
        showNotification(context)
    }

    private fun showNotification(context: Context) {
        ensureNotificationChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java)

        val quote = QUOTES.random()
        val openApp = PendingIntent.getActivity(context, 100,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val silence = PendingIntent.getBroadcast(context, 101,
            Intent(context, SilenceReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val interval = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_INTERVAL, AlarmScheduler.DEFAULT_INTERVAL_MILLIS)
        val nextText = formatInterval(interval)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_step_pulse)
            .setContentTitle("Time to move!")
            .setContentText(quote)
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                quote + "\n\nTake a short walk. Your next reminder is in " + nextText + "."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply {
                // Android 8+ reads vibration from the channel. Older versions
                // read it from the notification itself.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    setVibrate(VibrationPatterns.reminder())
                }
            }
            // This is a scheduled timer alert. Android 15 notification cooldown
            // reduces repetitive reminder vibration for up to two minutes; the
            // platform explicitly exempts CATEGORY_ALARM timer notifications.
            .setCategory(ReminderNotificationPolicy.category)
            // Reposting the same notification ID must remain alerting; the OS
            // may still apply user-controlled policies such as Do Not Disturb.
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .addAction(R.drawable.ic_step_pulse, "Silence vibration", silence)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val PREFS = "step_pulse_settings"
        const val KEY_ACTIVE = "reminders_active"
        const val KEY_INTERVAL = "reminder_interval_millis"
        const val KEY_NEXT_TRIGGER_AT = "next_reminder_at"
        const val KEY_LAST_ERROR = "last_reminder_error"
        // A new ID is required because v2 was created with vibration disabled;
        // Android does not let the app change that existing channel setting.
        const val CHANNEL_ID = "step_pulse_walk_v3"
        const val NOTIFICATION_ID = 2020

        private val QUOTES = listOf(
            "A little walk can make a big difference.",
            "Your future self will thank you for moving today.",
            "Small steps every day lead to big changes.",
            "Stand up, stretch, and give your mind a fresh start.",
            "You don't need a perfect workout. Just take this walk!",
            "Progress is built one step at a time.",
            "Move a little. Feel a little better.",
            "A short walk is a lovely gift to yourself.",
            "Keep going — every step counts!",
            "Breathe deeply, walk gently, and reset."
        )

        private fun formatInterval(millis: Long): String {
            val seconds = millis / 1000
            return when {
                seconds % 86400L == 0L -> (seconds / 86400L).toString() + " days"
                seconds % 3600L == 0L -> (seconds / 3600L).toString() + " hours"
                seconds % 60L == 0L -> (seconds / 60L).toString() + " minutes"
                else -> seconds.toString() + " seconds"
            }
        }

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java)
            // Never overwrite a channel after creation: the user owns its alert settings.
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Walking reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "StepPulse walking reminders with vibration"
                enableVibration(true)
                vibrationPattern = VibrationPatterns.reminder()
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }

        fun getVibrator(context: Context): Vibrator? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
    }
}

class SilenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ReminderReceiver.getVibrator(context)?.cancel()
        context.getSystemService(NotificationManager::class.java)
            .cancel(ReminderReceiver.NOTIFICATION_ID)
        // Silencing affects only this alert; it never changes the next alarm.
    }
}
