import { NOTIFICATION_TAG, VIBRATION_PATTERN_MS } from './reminderConfig';

let activeBrowserNotification: Notification | null = null;

export type NotificationPermissionState = NotificationPermission | 'unsupported';

export function isNotificationApiSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window;
}

export function getNotificationPermission(): NotificationPermissionState {
  if (!isNotificationApiSupported()) return 'unsupported';
  return Notification.permission;
}

export async function requestNotificationPermission(): Promise<NotificationPermissionState> {
  if (!isNotificationApiSupported()) return 'unsupported';
  if (Notification.permission === 'granted' || Notification.permission === 'denied') {
    return Notification.permission;
  }
  try {
    return await Notification.requestPermission();
  } catch {
    return Notification.permission;
  }
}

export function triggerVibration(): void {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(VIBRATION_PATTERN_MS);
    }
  } catch {
    // Browsers may block vibration before user interaction or on unsupported hardware.
  }
}

export function cancelVibration(): void {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(0);
    }
  } catch {
    // Ignore unsupported vibration cancellation.
  }
}

export function showBrowserNotification(
  quote: string,
  intervalLabel: string,
  options?: { isTest?: boolean }
): boolean {
  if (!isNotificationApiSupported() || Notification.permission !== 'granted') return false;
  closeBrowserNotification();
  try {
    const title = options?.isTest ? 'StepPulse test notification' : '🚶 Time to move!';
    const body = options?.isTest
      ? `${quote}\n\nNotifications are working. Your interval is set to every ${intervalLabel}.`
      : `${quote}\n\nTake a short walk. Next reminder in ${intervalLabel}.`;

    const notification = new Notification(title, {
      body,
      icon: '/step-pulse.svg',
      badge: '/step-pulse.svg',
      tag: options?.isTest ? `${NOTIFICATION_TAG}_test` : NOTIFICATION_TAG,
      requireInteraction: false,
      silent: false,
    });
    notification.onclick = () => {
      window.focus();
      notification.close();
    };
    notification.onclose = () => {
      if (activeBrowserNotification === notification) {
        activeBrowserNotification = null;
      }
    };
    activeBrowserNotification = notification;
    return true;
  } catch {
    // Some mobile browsers require a service worker for `new Notification()`.
    return false;
  }
}

export function closeBrowserNotification(): void {
  if (activeBrowserNotification) {
    try {
      activeBrowserNotification.close();
    } catch {
      // Ignore already-closed notification errors.
    }
    activeBrowserNotification = null;
  }
}
