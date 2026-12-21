package com.aravind.stepulse

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val active = context.getSharedPreferences(
            ReminderReceiver.PREFS, Context.MODE_PRIVATE
        ).getBoolean(ReminderReceiver.KEY_ACTIVE, false)
        if (active && AlarmScheduler.canSchedule(context)) {
            AlarmScheduler.scheduleNext(context)
        }
    }
}
