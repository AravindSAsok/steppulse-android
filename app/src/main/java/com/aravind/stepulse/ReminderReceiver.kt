package com.aravind.stepulse

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.provider.Settings
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val receivedAt = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LAST_RECEIVER_AT, receivedAt).apply()
        val active = prefs.getBoolean(KEY_ACTIVE, false)
        Log.i(TAG, "receiver_delivered active=$active receivedAt=$receivedAt")
        if (!active) {
            Log.i(TAG, "receiver_skipped reason=reminders_inactive")
            return
        }
        prefs.edit().putString(KEY_LAST_NOTIFICATION_SOURCE, SOURCE_SCHEDULED).apply()

        // Schedule first so a notification/vibrator failure cannot end the series.
        try {
            AlarmScheduler.scheduleNext(context)
            val nextAt = prefs.getLong(KEY_NEXT_TRIGGER_AT, 0L)
            prefs.edit().remove(KEY_LAST_ERROR)
                .putString(KEY_LAST_SCHEDULE_RESULT, "scheduled at $nextAt")
                .apply()
            Log.i(TAG, "next_alarm_scheduled triggerAt=$nextAt")
        } catch (error: SecurityException) {
            prefs.edit().putString(KEY_LAST_ERROR, "Exact alarm permission was revoked")
                .putString(KEY_LAST_SCHEDULE_RESULT, "failed: SecurityException")
                .apply()
            Log.e(TAG, "next_alarm_schedule_failed", error)
        }

        try {
            // Scheduled reminders run in the background. Let NotificationManager
            // deliver vibration through the notification channel instead of
            // relying on a direct Vibrator call from this receiver.
            showNotification(context)
        } catch (error: RuntimeException) {
            prefs.edit().putString(KEY_LAST_ERROR, "Notification post failed: " + error.javaClass.simpleName).apply()
            Log.e(TAG, "scheduled_notification_failed", error)
        }
    }

    fun testNow(context: Context) {
        // Manual test and scheduled reminder share the same notification builder.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_NOTIFICATION_SOURCE, SOURCE_MANUAL_TEST).apply()
        showNotification(context)
    }

    private fun showNotification(context: Context) {
        ensureNotificationChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.getNotificationChannel(CHANNEL_ID)
        } else null
        val pattern = channel?.vibrationPattern?.joinToString(",") ?: "pre-channel"
        val interruptionFilter = try {
            manager.currentInterruptionFilter
        } catch (_: SecurityException) {
            -1
        }
        val channelSound = channel?.sound?.toString() ?: "none"
        val channelAudioUsage = channel?.audioAttributes?.usage ?: -1
        Log.i(TAG, "notification_prepare source=${context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_NOTIFICATION_SOURCE, "unknown")} channel=$CHANNEL_ID importance=${channel?.importance} shouldVibrate=${channel?.shouldVibrate()} pattern=$pattern sound=$channelSound audioUsage=$channelAudioUsage interruptionFilter=$interruptionFilter")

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
        val postedAt = System.currentTimeMillis()
        val notificationPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val source = notificationPrefs.getString(KEY_LAST_NOTIFICATION_SOURCE, "unknown")
        val notificationEdit = notificationPrefs.edit()
            .putLong(KEY_LAST_NOTIFICATION_POSTED_AT, postedAt)
            .putString(KEY_LAST_NOTIFICATION_CHANNEL, CHANNEL_ID)
            .putString(KEY_LAST_NOTIFICATION_CATEGORY, ReminderNotificationPolicy.category)
            .putString(KEY_LAST_NOTIFICATION_RESULT, "notify() returned at $postedAt")
        if (source == SOURCE_SCHEDULED) {
            notificationEdit.putLong(KEY_LAST_SCHEDULED_NOTIFICATION_AT, postedAt)
        } else if (source == SOURCE_MANUAL_TEST) {
            notificationEdit.putLong(KEY_LAST_MANUAL_NOTIFICATION_AT, postedAt)
        }
        notificationEdit.apply()
        Log.i(TAG, "notification_post_returned source=$source id=$NOTIFICATION_ID channel=$CHANNEL_ID category=${ReminderNotificationPolicy.category} postedAt=$postedAt")
    }

    companion object {
        const val PREFS = "step_pulse_settings"
        const val KEY_ACTIVE = "reminders_active"
        const val KEY_INTERVAL = "reminder_interval_millis"
        const val KEY_NEXT_TRIGGER_AT = "next_reminder_at"
        const val KEY_LAST_ERROR = "last_reminder_error"
        const val KEY_LAST_RECEIVER_AT = "last_reminder_receiver_at"
        const val KEY_LAST_SCHEDULE_RESULT = "last_reminder_schedule_result"
        const val KEY_LAST_NOTIFICATION_POSTED_AT = "last_notification_posted_at"
        const val KEY_LAST_NOTIFICATION_SOURCE = "last_notification_source"
        const val KEY_LAST_NOTIFICATION_CHANNEL = "last_notification_channel"
        const val KEY_LAST_NOTIFICATION_CATEGORY = "last_notification_category"
        const val KEY_LAST_NOTIFICATION_RESULT = "last_notification_post_result"
        const val KEY_LAST_SCHEDULED_NOTIFICATION_AT = "last_scheduled_notification_at"
        const val KEY_LAST_MANUAL_NOTIFICATION_AT = "last_manual_notification_at"
        const val TAG = "StepPulseReminder"
        private const val SOURCE_SCHEDULED = "scheduled"
        private const val SOURCE_MANUAL_TEST = "manual_test"
        // v3 already exists on upgraded phones without a configured notification
        // sound. Android owns existing channel settings, so create v4 instead of
        // trying to mutate v3. User preferences and reminder alarms remain intact.
        const val CHANNEL_ID = "step_pulse_walk_v4"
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

            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: Settings.System.DEFAULT_NOTIFICATION_URI
            val soundAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Walking reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "StepPulse walking reminders with sound and vibration"
                enableVibration(true)
                vibrationPattern = VibrationPatterns.reminder()
                setSound(soundUri, soundAttributes)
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
