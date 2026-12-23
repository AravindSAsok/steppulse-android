package com.aravind.stepulse

import androidx.core.app.NotificationCompat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationPatternsTest {
    @Test
    fun scheduledReminderUsesAlarmTimerCategory() {
        assertEquals(NotificationCompat.CATEGORY_ALARM, ReminderNotificationPolicy.category)
    }

    @Test
    fun upgradedInstallationsUseANewVersionedSoundAndVibrationChannel() {
        assertEquals("step_pulse_walk_v4", ReminderReceiver.CHANNEL_ID)
    }

    @Test
    fun reminderPatternHasValidPausesAndActivePulses() {
        val pattern = VibrationPatterns.reminder()
        assertArrayEquals(longArrayOf(0, 450, 180, 450, 180, 700), pattern)
        assertTrue(VibrationPatterns.isValid(pattern))
    }

    @Test
    fun manualTestPatternIsDistinctAndValid() {
        val pattern = VibrationPatterns.manualTest()
        assertArrayEquals(longArrayOf(0, 350, 160, 350), pattern)
        assertTrue(VibrationPatterns.isValid(pattern))
    }

    @Test
    fun emptyOrZeroOnlyPatternsAreRejected() {
        assertFalse(VibrationPatterns.isValid(longArrayOf()))
        assertFalse(VibrationPatterns.isValid(longArrayOf(0, 0, 0)))
        assertFalse(VibrationPatterns.isValid(longArrayOf(-1, 200)))
    }

    @Test
    fun channelDiagnosticsRequireBothSoundAndVibration() {
        assertEquals(VibrationPatterns.ChannelStatus.NOT_CREATED,
            VibrationPatterns.channelStatus(false, 4, true, true))
        assertEquals(VibrationPatterns.ChannelStatus.BLOCKED,
            VibrationPatterns.channelStatus(true, 0, true, true))
        assertEquals(VibrationPatterns.ChannelStatus.LOW_IMPORTANCE,
            VibrationPatterns.channelStatus(true, 2, true, true))
        assertEquals(VibrationPatterns.ChannelStatus.VIBRATION_DISABLED,
            VibrationPatterns.channelStatus(true, 4, false, true))
        assertEquals(VibrationPatterns.ChannelStatus.SOUND_DISABLED,
            VibrationPatterns.channelStatus(true, 4, true, false))
        assertEquals(VibrationPatterns.ChannelStatus.SOUND_AND_VIBRATION_DISABLED,
            VibrationPatterns.channelStatus(true, 4, false, false))
        assertEquals(VibrationPatterns.ChannelStatus.READY,
            VibrationPatterns.channelStatus(true, 4, true, true))
    }
}
