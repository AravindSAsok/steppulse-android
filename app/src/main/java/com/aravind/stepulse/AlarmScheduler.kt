package com.aravind.stepulse

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object AlarmScheduler {
    const val DEFAULT_INTERVAL_MILLIS = 20L * 60L * 1000L
    const val MIN_INTERVAL_MILLIS = 10_000L
    const val MAX_INTERVAL_MILLIS = 200L * 24L * 60L * 60L * 1000L
    private const val REQUEST_CODE = 42020

    fun canSchedule(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun scheduleNext(context: Context) {
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS, Context.MODE_PRIVATE)
        val interval = prefs.getLong(ReminderReceiver.KEY_INTERVAL, DEFAULT_INTERVAL_MILLIS)
            .coerceIn(MIN_INTERVAL_MILLIS, MAX_INTERVAL_MILLIS)
        scheduleAt(context, System.currentTimeMillis() + interval)
    }

    fun scheduleAt(context: Context, triggerAt: Long) {
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS, Context.MODE_PRIVATE)
        val safeTriggerAt = triggerAt.coerceAtLeast(System.currentTimeMillis() + 1_000L)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context)
        prefs.edit().putLong(ReminderReceiver.KEY_NEXT_TRIGGER_AT, safeTriggerAt).apply()

        // Android rate-limits allow-while-idle alarms. Short intervals use ordinary
        // exact alarms; longer intervals can wake the device from Doze.
        val interval = prefs.getLong(ReminderReceiver.KEY_INTERVAL, DEFAULT_INTERVAL_MILLIS)
            .coerceIn(MIN_INTERVAL_MILLIS, MAX_INTERVAL_MILLIS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canSchedule(context)) {
            // Permission may be revoked during an active schedule. Keep a best-effort
            // inexact reminder rather than silently ending the repeating series.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pending)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            interval >= 9L * 60L * 1000L) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pending)
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, safeTriggerAt, pending)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
        context.getSharedPreferences(ReminderReceiver.PREFS, Context.MODE_PRIVATE)
            .edit().remove(ReminderReceiver.KEY_NEXT_TRIGGER_AT).apply()
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
