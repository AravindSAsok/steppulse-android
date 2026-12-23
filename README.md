# StepPulse ❤️

A tiny offline-first native Android walking reminder. The default reminder interval is 20 minutes, and you can customize it from 10 seconds up to 200 days. Reminders provide a notification with vibration, Android's default notification sound, and a rotating motivational quote.

## Behavior
- Choose an interval in seconds, minutes, hours, or days (10 seconds–200 days).
- Start and stop the reminder schedule from inside the app.
- Use **Test notification (sound + vibration)** to check notification-channel alert delivery immediately.
- Use **Test device vibration** to test the phone's vibrator independently.
- Android's notification channel controls alert sound and vibration; the app creates a new channel on upgrade so existing channel preferences are not silently overwritten. Users can change both in StepPulse's walking reminder notification settings.
- Notification action **Silence vibration** silences only the current vibration and dismisses that notification. It never cancels the next reminder.
- Exact alarms are used where Android allows them. Android 12+ requires **Alarms & reminders** access for exact scheduling.
- Notification permission is requested on Android 13+; notification channel settings can also be disabled by the user.
- The active schedule is restored after device reboot.
- For Samsung devices, allow notifications and Alarms & reminders. If reminders are delayed or stopped, set StepPulse battery usage to **Unrestricted** in system app settings.
- Android may defer short intervals during Doze/battery-saving mode. A 10-second interval is best-effort while the device is awake; Android does not guarantee 10-second background delivery without a continuously running foreground service.
- No account, internet, analytics, ads, or backend.

## Build
Open with Android Studio, or run `gradle :app:assembleDebug` with JDK 17 and Android SDK installed. GitHub Actions builds the debug APK on every push to `main` and publishes it as the `StepPulse-debug-apk` artifact.

Minimum Android: 8.0 (API 26).
