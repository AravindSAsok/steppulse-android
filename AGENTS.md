# StepPulse Android — Agent Instructions

- This is a small, personal, native Android walking-reminder app. Keep scope limited to walking reminders.
- Default reminder interval is 20 minutes; users may configure intervals from 10 seconds to 200 days.
- Read this file before every repository task and follow it.
- Use Kotlin and the Android SDK; keep dependencies minimal.
- Preserve the red/pink visual theme and offline-first behavior.
- Never add accounts, analytics, ads, network calls, or unrelated features.
- Treat Android exact-alarm access, notification permission/channel settings, Doze, and OEM battery management as core reliability concerns.
- Short intervals (under 9 minutes) cannot be guaranteed while Android is in Doze with ordinary alarms; do not claim otherwise or add a permanent foreground service without explicit approval.
- Verify builds through the GitHub Actions APK workflow. Do not claim an APK exists until a successful workflow artifact is available.
- Keep notification actions distinct: silencing the current vibration must never stop or postpone future reminders. Only the in-app Stop control disables the reminder schedule.
