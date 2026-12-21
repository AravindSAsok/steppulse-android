# StepPulse Android — Agent Instructions

- This is a small, personal, native Android app. Keep scope limited to 20-minute walking reminders.
- Read this file before every repository task and follow it.
- Use Kotlin and the Android SDK; keep dependencies minimal.
- Preserve the red/pink visual theme and offline-first behavior.
- Never add accounts, analytics, ads, network calls, or unrelated features.
- Verify builds through the GitHub Actions APK workflow. Do not claim an APK exists until a successful workflow artifact is available.
- Keep notification actions distinct: silencing the current vibration must never stop or postpone future reminders. Only the in-app Stop control disables the reminder schedule.
