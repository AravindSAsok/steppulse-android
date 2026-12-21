package com.aravind.stepulse

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return

        vibrate(context)
        showNotification(context)
        AlarmScheduler.scheduleNext(context)
    }

    private fun vibrate(context: Context) {
        val pattern = longArrayOf(0, 450, 180, 450, 180, 700)
        val effect = VibrationEffect.createWaveform(pattern, -1)
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator.vibrate(effect)
    }

    private fun showNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Walking reminders", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "A gentle nudge to get up and walk every 20 minutes"
                enableVibration(false)
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }

        val quote = QUOTES.random()
        val openApp = PendingIntent.getActivity(
            context, 100, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val silence = PendingIntent.getBroadcast(
            context, 101, Intent(context, SilenceReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_step_pulse)
            .setContentTitle("🚶 Time to move!")
            .setContentText(quote)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$quote\n\nTake a short walk. Your next reminder is in 20 minutes."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .addAction(R.drawable.ic_step_pulse, "Silence vibration", silence)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val PREFS = "step_pulse_settings"
        const val KEY_ACTIVE = "reminders_active"
        const val CHANNEL_ID = "step_pulse_walk"
        const val NOTIFICATION_ID = 2020

        private val QUOTES = listOf(
            "A little walk can make a big difference. 🌸",
            "Your future self will thank you for moving today. ❤️",
            "Small steps every day lead to big changes.",
            "Stand up, stretch, and give your mind a fresh start. ✨",
            "You don't need a perfect workout. Just take this walk!",
            "Progress is built one step at a time. 👣",
            "Move a little. Feel a little better.",
            "A short walk is a lovely gift to yourself. 💗",
            "Keep going — every step counts!",
            "Breathe deeply, walk gently, and reset."
        )
    }
}

class SilenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator.cancel()
        context.getSystemService(NotificationManager::class.java)
            .cancel(ReminderReceiver.NOTIFICATION_ID)
        // Intentionally leave the active flag and next alarm untouched.
    }
}
