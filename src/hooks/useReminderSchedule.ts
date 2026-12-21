import { useCallback, useEffect, useRef, useState } from 'react';
import {
  cancelVibration,
  closeBrowserNotification,
  getNotificationPermission,
  NotificationPermissionState,
  requestNotificationPermission,
  showBrowserNotification,
  triggerVibration,
} from '../lib/notifications';
import {
  formatIntervalLabel,
  intervalToMillis,
  IntervalUnit,
  pickRandomQuote,
  STORAGE_KEY,
} from '../lib/reminderConfig';
import {
  loadScheduleState,
  PersistedScheduleState,
  saveScheduleState,
} from '../lib/storage';

export interface ToastMessage {
  id: number;
  text: string;
}

export function useReminderSchedule() {
  const [state, setState] = useState<PersistedScheduleState>(() => loadScheduleState());
  const [now, setNow] = useState(() => Date.now());
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const [isStarting, setIsStarting] = useState(false);
  const [permission, setPermission] = useState<NotificationPermissionState>(() =>
    getNotificationPermission()
  );

  const stateRef = useRef(state);
  stateRef.current = state;

  const lastQuoteRef = useRef<string | undefined>(state.activeNotification?.quote);
  const toastTimerRef = useRef<number | null>(null);
  const triggerTimerRef = useRef<number | null>(null);
  const firingRef = useRef(false);

  const showToast = useCallback((text: string) => {
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    setToast({ id: Date.now(), text });
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
      toastTimerRef.current = null;
    }, 4500);
  }, []);

  const clearScheduledTimer = useCallback(() => {
    if (triggerTimerRef.current !== null) {
      window.clearTimeout(triggerTimerRef.current);
      triggerTimerRef.current = null;
    }
  }, []);

  const persistState = useCallback((next: PersistedScheduleState) => {
    stateRef.current = next;
    setState(next);
    saveScheduleState(next);
  }, []);

  const fireReminder = useCallback(() => {
    const current = stateRef.current;
    if (!current.remindersActive || firingRef.current) return;

    firingRef.current = true;
    const firedAt = Date.now();
    const quote = pickRandomQuote(lastQuoteRef.current);
    lastQuoteRef.current = quote;
    const intervalLabel = formatIntervalLabel(current.intervalValue, current.intervalUnit);
    const nextTriggerAt = firedAt + current.intervalMs;

    triggerVibration();
    showBrowserNotification(quote, intervalLabel);

    persistState({
      ...current,
      nextTriggerAt,
      activeNotification: { id: firedAt, quote, firedAt, isTest: false },
    });
    setNow(firedAt);
    firingRef.current = false;
  }, [persistState]);

  const checkDueReminder = useCallback(() => {
    const current = stateRef.current;
    if (!current.remindersActive) return;

    const currentTime = Date.now();
    if (current.nextTriggerAt === null) {
      persistState({
        ...current,
        nextTriggerAt: currentTime + current.intervalMs,
      });
      setNow(currentTime);
      return;
    }

    if (currentTime >= current.nextTriggerAt) {
      fireReminder();
    } else {
      setNow(currentTime);
    }
  }, [fireReminder, persistState]);

  // Single authoritative schedule timer + lightweight tick for countdown updates and tab wake-up catch-up.
  useEffect(() => {
    clearScheduledTimer();

    if (!state.remindersActive) return;

    checkDueReminder();

    const target = stateRef.current.nextTriggerAt;
    if (target !== null) {
      const delay = Math.max(0, target - Date.now());
      triggerTimerRef.current = window.setTimeout(() => {
        checkDueReminder();
      }, delay);
    }

    const tickMs = state.intervalMs <= 60_000 ? 250 : 1000;
    const tickInterval = window.setInterval(() => {
      checkDueReminder();
    }, tickMs);

    const handleVisibilityOrFocus = () => {
      setPermission(getNotificationPermission());
      if (document.visibilityState === 'visible') {
        checkDueReminder();
      }
    };

    document.addEventListener('visibilitychange', handleVisibilityOrFocus);
    window.addEventListener('focus', handleVisibilityOrFocus);

    return () => {
      clearScheduledTimer();
      window.clearInterval(tickInterval);
      document.removeEventListener('visibilitychange', handleVisibilityOrFocus);
      window.removeEventListener('focus', handleVisibilityOrFocus);
    };
  }, [
    state.remindersActive,
    state.nextTriggerAt,
    state.intervalMs,
    checkDueReminder,
    clearScheduledTimer,
  ]);

  // Refresh permission status when returning to the tab even while idle.
  useEffect(() => {
    const syncPermission = () => setPermission(getNotificationPermission());
    window.addEventListener('focus', syncPermission);
    return () => window.removeEventListener('focus', syncPermission);
  }, []);

  // Keep multiple open tabs synchronized via localStorage events.
  useEffect(() => {
    const handleStorage = (event: StorageEvent) => {
      if (event.key !== STORAGE_KEY) return;
      const loaded = loadScheduleState();
      stateRef.current = loaded;
      setState(loaded);
      setNow(Date.now());
      if (!loaded.remindersActive && !loaded.activeNotification?.isTest) {
        cancelVibration();
        closeBrowserNotification();
      }
    };

    window.addEventListener('storage', handleStorage);
    return () => window.removeEventListener('storage', handleStorage);
  }, []);

  useEffect(() => {
    return () => {
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
      clearScheduledTimer();
    };
  }, [clearScheduledTimer]);

  const startReminders = useCallback(async () => {
    if (stateRef.current.remindersActive || isStarting) return;
    setIsStarting(true);

    try {
      let currentPermission = getNotificationPermission();
      if (currentPermission === 'default') {
        currentPermission = await requestNotificationPermission();
      }
      setPermission(currentPermission);

      const current = stateRef.current;
      const startedAt = Date.now();
      const intervalLabel = formatIntervalLabel(current.intervalValue, current.intervalUnit);

      clearScheduledTimer();
      persistState({
        ...current,
        remindersActive: true,
        nextTriggerAt: startedAt + current.intervalMs,
        activeNotification: null,
      });
      setNow(startedAt);

      if (currentPermission === 'denied') {
        showToast(
          `Reminders ON (every ${intervalLabel}). Browser notifications are blocked, so alerts appear in-app.`
        );
      } else {
        showToast(`You're all set! First reminder in ${intervalLabel}. 💗`);
      }
    } finally {
      setIsStarting(false);
    }
  }, [clearScheduledTimer, isStarting, persistState, showToast]);

  const stopReminders = useCallback(() => {
    if (!stateRef.current.remindersActive) return;

    clearScheduledTimer();
    cancelVibration();
    closeBrowserNotification();

    persistState({
      ...stateRef.current,
      remindersActive: false,
      nextTriggerAt: null,
      activeNotification: null,
    });
    setNow(Date.now());
    showToast('Reminders stopped.');
  }, [clearScheduledTimer, persistState, showToast]);

  const applyInterval = useCallback(
    (value: number, unit: IntervalUnit) => {
      const intervalMs = intervalToMillis(value, unit);
      const current = stateRef.current;
      const label = formatIntervalLabel(value, unit);
      const updatedAt = Date.now();

      clearScheduledTimer();

      if (current.remindersActive) {
        persistState({
          ...current,
          intervalValue: value,
          intervalUnit: unit,
          intervalMs,
          nextTriggerAt: updatedAt + intervalMs,
        });
        setNow(updatedAt);
        showToast(`Interval saved: every ${label}. Schedule restarted.`);
      } else {
        persistState({
          ...current,
          intervalValue: value,
          intervalUnit: unit,
          intervalMs,
          nextTriggerAt: null,
        });
        showToast(`Interval saved: every ${label}.`);
      }
    },
    [clearScheduledTimer, persistState, showToast]
  );

  const sendTestNotification = useCallback(async () => {
    let currentPermission = getNotificationPermission();
    if (currentPermission === 'default') {
      currentPermission = await requestNotificationPermission();
    }
    setPermission(currentPermission);

    const current = stateRef.current;
    const firedAt = Date.now();
    const quote = pickRandomQuote(lastQuoteRef.current);
    lastQuoteRef.current = quote;
    const label = formatIntervalLabel(current.intervalValue, current.intervalUnit);

    triggerVibration();
    const browserShown = showBrowserNotification(quote, label, { isTest: true });

    // Leaves remindersActive and nextTriggerAt completely untouched.
    persistState({
      ...current,
      activeNotification: { id: firedAt, quote, firedAt, isTest: true },
    });

    if (browserShown) {
      showToast('Test notification sent.');
    } else if (currentPermission === 'denied') {
      showToast('Browser notifications are blocked — shown in-app instead.');
    } else {
      showToast('Test alert shown in-app.');
    }
  }, [persistState, showToast]);

  /**
   * Intentionally leaves remindersActive and nextTriggerAt untouched.
   * Only Stop reminders disables the active schedule.
   */
  const silenceCurrentNotification = useCallback(() => {
    cancelVibration();
    closeBrowserNotification();

    const current = stateRef.current;
    persistState({
      ...current,
      activeNotification: null,
    });
  }, [persistState]);

  const remainingMs =
    state.remindersActive && state.nextTriggerAt !== null
      ? Math.max(0, state.nextTriggerAt - now)
      : state.intervalMs;

  return {
    remindersActive: state.remindersActive,
    intervalValue: state.intervalValue,
    intervalUnit: state.intervalUnit,
    intervalMs: state.intervalMs,
    nextTriggerAt: state.nextTriggerAt,
    activeNotification: state.activeNotification,
    remainingMs,
    isStarting,
    permission,
    toast,
    startReminders,
    stopReminders,
    applyInterval,
    sendTestNotification,
    silenceCurrentNotification,
  };
}
