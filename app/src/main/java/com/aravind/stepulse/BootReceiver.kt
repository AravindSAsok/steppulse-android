package com.aravind.stepulse

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS, Context.MODE_PRIVATE)
        val active = prefs.getBoolean(ReminderReceiver.KEY_ACTIVE, false)
        if (active && AlarmScheduler.canSchedule(context)) {
            try {
                AlarmScheduler.scheduleNext(context)
            } catch (_: SecurityException) {
                prefs.edit().putString(
                    ReminderReceiver.KEY_LAST_ERROR, "Allow alarms & reminders to resume StepPulse"
                ).apply()
            }
        }
    }
}
