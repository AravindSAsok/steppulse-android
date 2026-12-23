package com.aravind.stepulse

import androidx.core.app.NotificationCompat

/**
 * StepPulse notifications are scheduled timer alerts.
 *
 * CATEGORY_ALARM is the platform category for an alarm or timer. Android 15's
 * notification cooldown explicitly exempts alarm-category notifications from
 * repetitive-alert attenuation. This does not bypass channel settings or DND.
 */
internal object ReminderNotificationPolicy {
    val category: String = NotificationCompat.CATEGORY_ALARM
}
