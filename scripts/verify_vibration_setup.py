#!/usr/bin/env python3
"""Static regression checks for StepPulse notification sound and vibration paths."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
main = (ROOT / "app/src/main/java/com/aravind/stepulse/MainActivity.kt").read_text(encoding="utf-8")
receiver = (ROOT / "app/src/main/java/com/aravind/stepulse/ReminderReceiver.kt").read_text(encoding="utf-8")
patterns = (ROOT / "app/src/main/java/com/aravind/stepulse/VibrationPatterns.kt").read_text(encoding="utf-8")
policy = (ROOT / "app/src/main/java/com/aravind/stepulse/ReminderNotificationPolicy.kt").read_text(encoding="utf-8")
gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
workflow = (ROOT / ".github/workflows/android-apk.yml").read_text(encoding="utf-8")
tests = (ROOT / "app/src/test/java/com/aravind/stepulse/VibrationPatternsTest.kt").read_text(encoding="utf-8")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"FAIL: {message}")


require('android.permission.VIBRATE' in manifest, "VIBRATE permission is missing")
require('android.permission.POST_NOTIFICATIONS' in manifest, "notification permission declaration is missing")
require('const val CHANNEL_ID = "step_pulse_walk_v4"' in receiver,
        "new v4 channel is not the active production channel")
require('RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)' in receiver,
        "channel does not use Android's default notification sound URI")
require('AudioAttributes.USAGE_NOTIFICATION' in receiver and
        'AudioAttributes.CONTENT_TYPE_SONIFICATION' in receiver,
        "notification audio attributes are missing")
require('setSound(soundUri, soundAttributes)' in receiver,
        "new channel does not explicitly configure notification sound")
require('getNotificationChannel(CHANNEL_ID) != null) return' in receiver,
        "existing user channel settings are not explicitly preserved")
require('NotificationManager.IMPORTANCE_HIGH' in receiver, "new reminder channel is not HIGH importance")
require('enableVibration(true)' in receiver, "new reminder channel does not enable vibration")
require('vibrationPattern = VibrationPatterns.reminder()' in receiver,
        "new reminder channel has no shared vibration pattern")
require('ensureNotificationChannel(context)' in receiver, "notification path does not ensure channel creation")
require('channel?.sound?.toString()' in receiver and 'channel?.audioAttributes?.usage' in receiver,
        "receiver logs omit actual channel sound/audio attributes")
require('KEY_LAST_SCHEDULED_NOTIFICATION_AT' in receiver and 'KEY_LAST_MANUAL_NOTIFICATION_AT' in receiver,
        "scheduled and manual notification timestamps are not tracked separately")

receiver_on_receive = receiver.split('override fun onReceive', 1)[1].split('fun testNow', 1)[0]
require('AlarmScheduler.scheduleNext(context)' in receiver_on_receive,
        "scheduled reminder no longer schedules the next alarm before notifying")
require('showNotification(context)' in receiver_on_receive,
        "scheduled reminder does not post its notification")
silence_receiver = receiver.split('class SilenceReceiver', 1)[1]
require('AlarmScheduler.cancel' not in silence_receiver and 'KEY_ACTIVE' not in silence_receiver,
        "silencing a single notification must not cancel the reminder schedule")

require('fun testDeviceVibration()' in main, "separate direct-device vibration test is missing")
require('VibrationEffect.createWaveform(VibrationPatterns.manualTest(), -1)' in main,
        "manual vibration test does not request an independent device vibration")
require('Test notification (sound + vibration)' in main,
        "notification test UI does not describe both alert modalities")
require('Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS' in main,
        "channel-specific notification settings shortcut is missing")
require('Settings.EXTRA_CHANNEL_ID' in main, "channel settings shortcut does not target the reminder channel")
require('channel?.shouldVibrate()' in main and 'channel?.sound != null' in main,
        "actual channel vibration and sound states are not inspected")
require('fun buildVibrationDiagnostics()' in main, "copyable on-device alert diagnostics are missing")
require('ChannelShouldVibrate=' in main and 'ChannelHasSound=' in main and 'ChannelSound=' in main,
        "diagnostic report omits actual channel sound/vibration state")
require('ChannelAudioUsage=' in main and 'ChannelAudioContentType=' in main,
        "diagnostic report omits channel audio attributes")
require('RingerMode=' in main and 'InterruptionFilter=' in main,
        "diagnostic report omits ringer mode or DND/interruption filter")
require('LastScheduledNotificationAt=' in main and 'LastManualNotificationTestAt=' in main,
        "diagnostic report omits separate scheduled/manual notification timestamps")
require('catch (_: SecurityException)' in main and 'catch (_: SecurityException)' in receiver,
        "DND diagnostics must not crash without notification-policy access")
require('DeviceIdle=' in main, "diagnostic report omits device idle state")
require('receiver_delivered active=' in receiver, "scheduled receiver execution is not logged")
require('notification_prepare source=' in receiver, "notification channel state is not logged before posting")
require('notification_post_returned source=' in receiver, "notification post result is not logged")
require('KEY_LAST_RECEIVER_AT' in receiver, "last scheduled receiver timestamp is not persisted")
require('NotificationCompat.CATEGORY_ALARM' in policy,
        "scheduled timer notifications are not classified as alarm/timer notifications")
require('.setCategory(ReminderNotificationPolicy.category)' in receiver,
        "reminder notification does not use the alarm/timer category")
require('.setOnlyAlertOnce(false)' in receiver,
        "repeated notification updates are configured not to alert again")
require('CATEGORY_REMINDER' not in receiver,
        "scheduled timer notification still uses the cooldown-attenuated reminder category")

require('fun isValid(pattern: LongArray)' in patterns, "vibration-pattern validation helper is missing")
require('channelDiagnosticsRequireBothSoundAndVibration' in tests,
        "unit tests do not cover channel sound/vibration readiness")
require('upgradedInstallationsUseANewVersionedSoundAndVibrationChannel' in tests,
        "unit tests do not cover the v4 migration")
require('testImplementation("junit:junit:4.13.2")' in gradle, "JUnit unit-test dependency is missing")
require(':app:testDebugUnitTest' in workflow, "APK workflow does not execute unit tests")
require('verify_launcher_icon.py' in workflow, "APK workflow no longer verifies launcher icon integrity")

print("PASS: vibration and notification permission declarations")
print("PASS: new v4 channel configures default notification sound, audio attributes and vibration")
print("PASS: existing channels are left untouched and new installations/upgrades use v4")
print("PASS: scheduled and manual notifications use the same production channel")
print("PASS: scheduled reminders continue independently of the single-notification silence action")
print("PASS: direct-device vibration test remains separate from notification-channel alerts")
print("PASS: notification test and diagnostics expose sound, vibration, ringer and DND state")
print("PASS: separate timestamps distinguish scheduled delivery from manual notification tests")
print("PASS: scheduled receiver and notification pipeline retain structured logging")
print("PASS: unit tests and launcher-icon verification are enforced by CI")
