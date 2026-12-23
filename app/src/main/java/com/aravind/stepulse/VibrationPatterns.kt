package com.aravind.stepulse

/**
 * Shared vibration definitions and notification-channel diagnostics.
 *
 * Android notification-channel preferences are user-controlled after channel
 * creation. These helpers report that state; they never attempt to override it.
 */
internal object VibrationPatterns {
    enum class ChannelStatus {
        READY,
        VIBRATION_DISABLED,
        SOUND_DISABLED,
        SOUND_AND_VIBRATION_DISABLED,
        BLOCKED,
        LOW_IMPORTANCE,
        NOT_CREATED
    }

    fun reminder(): LongArray = longArrayOf(0, 450, 180, 450, 180, 700)

    fun manualTest(): LongArray = longArrayOf(0, 350, 160, 350)

    fun isValid(pattern: LongArray): Boolean =
        pattern.isNotEmpty() && pattern.all { it >= 0L } && pattern.any { it > 0L }

    fun channelStatus(
        channelExists: Boolean,
        importance: Int,
        shouldVibrate: Boolean,
        hasSound: Boolean
    ): ChannelStatus {
        if (!channelExists) return ChannelStatus.NOT_CREATED
        if (importance == 0) return ChannelStatus.BLOCKED
        if (importance < 3) return ChannelStatus.LOW_IMPORTANCE
        if (!shouldVibrate && !hasSound) return ChannelStatus.SOUND_AND_VIBRATION_DISABLED
        if (!shouldVibrate) return ChannelStatus.VIBRATION_DISABLED
        if (!hasSound) return ChannelStatus.SOUND_DISABLED
        return ChannelStatus.READY
    }
}
