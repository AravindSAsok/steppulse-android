# StepPulse ❤️

A tiny offline-first walking reminder web app, rewritten in React from the original Android project (`AravindSAsok/steppulse-android`). Start your day once; StepPulse reminds you to walk on your chosen interval (default 20 minutes, or any custom interval from 1 second to 24 hours) with vibration where supported, browser and in-app notifications, and rotating motivational messages.

## Behavior
- Enable or stop reminders from inside the app.
- Choose a quick preset (`10s`, `20s`, `30s`, `1m`, `2m`, `5m`, `10m`, `20m`, `30m`, `45m`, `60m`) or enter a custom whole number in **Seconds**, **Minutes**, or **Hours** and click **Save Interval**.
- Changing the interval while reminders are active cancels the previous timer and starts a fresh schedule with the new interval (preventing duplicate timers).
- **Send Test Notification** fires an immediate reminder alert and vibration without changing or canceling your active schedule.
- **Silence vibration** cancels the current vibration and dismisses the current alert without canceling or postponing the next scheduled reminder. Only **Stop reminders** disables the schedule.
- Schedule state and custom interval persist in `localStorage` across page reloads.

## Development
```bash
npm install
npm run dev
```

Build for production:
```bash
npm run build
```

## Notes & Platform Differences
- This workspace runs the React/Vite web version of StepPulse (no Android SDK, JDK, or Gradle is installed in this environment).
- Short intervals like 10 seconds run accurately while the tab stays open; browsers may throttle background tabs.
- Vibration uses the Web Vibration API (`navigator.vibrate([450, 180, 450, 180, 700])`), which is supported on mobile browsers such as Chrome on Android and safely ignored elsewhere.
