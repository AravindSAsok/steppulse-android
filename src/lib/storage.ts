import {
  DEFAULT_INTERVAL_MILLIS,
  DEFAULT_INTERVAL_UNIT,
  DEFAULT_INTERVAL_VALUE,
  intervalToMillis,
  IntervalUnit,
  isValidIntervalUnit,
  MAX_INTERVAL_MILLIS,
  MIN_INTERVAL_MILLIS,
  STORAGE_KEY,
} from './reminderConfig';

export interface ActiveNotificationState {
  id: number;
  quote: string;
  firedAt: number;
  isTest?: boolean;
}

export interface PersistedScheduleState {
  remindersActive: boolean;
  intervalValue: number;
  intervalUnit: IntervalUnit;
  intervalMs: number;
  nextTriggerAt: number | null;
  activeNotification: ActiveNotificationState | null;
}

const DEFAULT_STATE: PersistedScheduleState = {
  remindersActive: false,
  intervalValue: DEFAULT_INTERVAL_VALUE,
  intervalUnit: DEFAULT_INTERVAL_UNIT,
  intervalMs: DEFAULT_INTERVAL_MILLIS,
  nextTriggerAt: null,
  activeNotification: null,
};

export function loadScheduleState(): PersistedScheduleState {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_STATE;
    const parsed = JSON.parse(raw) as Partial<PersistedScheduleState>;

    const unit: IntervalUnit = isValidIntervalUnit(parsed.intervalUnit)
      ? parsed.intervalUnit
      : DEFAULT_INTERVAL_UNIT;
    const rawValue =
      typeof parsed.intervalValue === 'number' && Number.isInteger(parsed.intervalValue)
        ? parsed.intervalValue
        : DEFAULT_INTERVAL_VALUE;
    const computedMs = intervalToMillis(rawValue, unit);
    const validInterval =
      rawValue > 0 && computedMs >= MIN_INTERVAL_MILLIS && computedMs <= MAX_INTERVAL_MILLIS;

    const intervalValue = validInterval ? rawValue : DEFAULT_INTERVAL_VALUE;
    const intervalUnit = validInterval ? unit : DEFAULT_INTERVAL_UNIT;
    const intervalMs = validInterval ? computedMs : DEFAULT_INTERVAL_MILLIS;

    const remindersActive = Boolean(parsed.remindersActive);
    const nextTriggerAt =
      typeof parsed.nextTriggerAt === 'number' && Number.isFinite(parsed.nextTriggerAt)
        ? parsed.nextTriggerAt
        : null;
    const activeNotification =
      parsed.activeNotification &&
      typeof parsed.activeNotification.quote === 'string' &&
      typeof parsed.activeNotification.firedAt === 'number'
        ? {
            id:
              typeof parsed.activeNotification.id === 'number'
                ? parsed.activeNotification.id
                : parsed.activeNotification.firedAt,
            quote: parsed.activeNotification.quote,
            firedAt: parsed.activeNotification.firedAt,
            isTest: Boolean(parsed.activeNotification.isTest),
          }
        : null;

    return {
      remindersActive,
      intervalValue,
      intervalUnit,
      intervalMs,
      nextTriggerAt: remindersActive ? nextTriggerAt : null,
      activeNotification: remindersActive || activeNotification?.isTest ? activeNotification : null,
    };
  } catch {
    return DEFAULT_STATE;
  }
}

export function saveScheduleState(state: PersistedScheduleState): void {
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Ignore storage quota or private-mode access errors cleanly.
  }
}
