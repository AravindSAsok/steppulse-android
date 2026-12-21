# StepPulse ❤️

A tiny offline-first Android walking reminder. Start your day once; StepPulse reminds you to walk every 20 minutes with vibration, a notification, and a rotating motivational quote.

## Behavior
- Start and stop the reminder schedule from inside the app.
- Notification action **Silence vibration** silences only the current vibration and dismisses that notification. It never cancels the next reminder.
- Exact alarms are requested for the 20-minute schedule. Android may require the user to grant **Alarms & reminders** access.
- Notification permission is requested on Android 13+.
- The active schedule is restored after device reboot.
- No account, internet, analytics, ads, or backend.

## Build
Open with Android Studio, or run `gradle :app:assembleDebug` with JDK 17 and Android SDK installed. GitHub Actions builds the debug APK on every push to `main` and publishes it as the `StepPulse-debug-apk` artifact.

Minimum Android: 8.0 (API 26).
