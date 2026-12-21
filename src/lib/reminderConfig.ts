/**
 * Core reminder configuration and custom interval helpers for StepPulse.
 */
export type IntervalUnit = 'seconds' | 'minutes' | 'hours';

export interface IntervalPreset {
  label: string;
  value: number;
  unit: IntervalUnit;
  ms: number;
}

export const DEFAULT_INTERVAL_VALUE = 20;
export const DEFAULT_INTERVAL_UNIT: IntervalUnit = 'minutes';
export const DEFAULT_INTERVAL_MILLIS = DEFAULT_INTERVAL_VALUE * 60 * 1000;

export const MIN_INTERVAL_MILLIS = 1000; // 1 second
export const MAX_INTERVAL_MILLIS = 24 * 60 * 60 * 1000; // 24 hours

export const UNIT_TO_MILLIS: Record<IntervalUnit, number> = {
  seconds: 1000,
  minutes: 60 * 1000,
  hours: 60 * 60 * 1000,
};

export const UNIT_LABELS: Record<IntervalUnit, string> = {
  seconds: 'Seconds',
  minutes: 'Minutes',
  hours: 'Hours',
};

export const INTERVAL_PRESETS: readonly IntervalPreset[] = [
  { label: '10s', value: 10, unit: 'seconds', ms: 10_000 },
  { label: '20s', value: 20, unit: 'seconds', ms: 20_000 },
  { label: '30s', value: 30, unit: 'seconds', ms: 30_000 },
  { label: '1m', value: 1, unit: 'minutes', ms: 60_000 },
  { label: '2m', value: 2, unit: 'minutes', ms: 120_000 },
  { label: '5m', value: 5, unit: 'minutes', ms: 300_000 },
  { label: '10m', value: 10, unit: 'minutes', ms: 600_000 },
  { label: '20m', value: 20, unit: 'minutes', ms: 1_200_000 },
  { label: '30m', value: 30, unit: 'minutes', ms: 1_800_000 },
  { label: '45m', value: 45, unit: 'minutes', ms: 2_700_000 },
  { label: '60m', value: 60, unit: 'minutes', ms: 3_600_000 },
];

/**
 * Exact Android vibration waveform: longArrayOf(0, 450, 180, 450, 180, 700)
 */
export const VIBRATION_PATTERN_MS: number[] = [450, 180, 450, 180, 700];

export const STORAGE_KEY = 'step_pulse_settings';
export const NOTIFICATION_TAG = 'step_pulse_walk';

export const MOTIVATIONAL_QUOTES: readonly string[] = [
  'Time to take a short walk!',
  "You've been sitting for a while. Let's move!",
  'Take a few steps and refresh yourself.',
  'Time to get up and stretch your legs.',
  'A little walk can make a big difference. 🌸',
  'Your future self will thank you for moving today. ❤️',
  'Small steps every day lead to big changes.',
  'Stand up, stretch, and give your mind a fresh start. ✨',
  "You don't need a perfect workout. Just take this walk!",
  'Progress is built one step at a time. 👣',
  'Move a little. Feel a little better.',
  'A short walk is a lovely gift to yourself. 💗',
  'Keep going — every step counts!',
  'Breathe deeply, walk gently, and reset.',
];

export function pickRandomQuote(previousQuote?: string): string {
  if (MOTIVATIONAL_QUOTES.length <= 1) return MOTIVATIONAL_QUOTES[0];
  let next = MOTIVATIONAL_QUOTES[Math.floor(Math.random() * MOTIVATIONAL_QUOTES.length)];
  if (next === previousQuote) {
    next = MOTIVATIONAL_QUOTES[(MOTIVATIONAL_QUOTES.indexOf(next) + 1) % MOTIVATIONAL_QUOTES.length];
  }
  return next;
}

export function isValidIntervalUnit(value: unknown): value is IntervalUnit {
  return value === 'seconds' || value === 'minutes' || value === 'hours';
}

export function intervalToMillis(value: number, unit: IntervalUnit): number {
  return value * UNIT_TO_MILLIS[unit];
}

export function validateIntervalInput(
  rawValue: string,
  unit: IntervalUnit
): { ok: true; value: number; unit: IntervalUnit; ms: number } | { ok: false; error: string } {
  const trimmed = rawValue.trim();
  if (!trimmed) {
    return { ok: false, error: 'Enter a number greater than zero.' };
  }
  if (!/^\d+$/.test(trimmed)) {
    return { ok: false, error: 'Enter a whole number greater than zero.' };
  }
  const value = Number.parseInt(trimmed, 10);
  if (!Number.isSafeInteger(value) || value <= 0) {
    return { ok: false, error: 'Interval must be greater than zero.' };
  }
  const ms = intervalToMillis(value, unit);
  if (ms < MIN_INTERVAL_MILLIS) {
    return { ok: false, error: 'Minimum interval is 1 second.' };
  }
  if (ms > MAX_INTERVAL_MILLIS) {
    return { ok: false, error: 'Maximum interval is 24 hours (86,400 seconds).' };
  }
  return { ok: true, value, unit, ms };
}

export function formatIntervalLabel(value: number, unit: IntervalUnit): string {
  const singular = unit.slice(0, -1);
  return `${value} ${value === 1 ? singular : unit}`;
}

export function formatIntervalFromMs(ms: number): string {
  if (ms >= UNIT_TO_MILLIS.hours && ms % UNIT_TO_MILLIS.hours === 0) {
    return formatIntervalLabel(ms / UNIT_TO_MILLIS.hours, 'hours');
  }
  if (ms >= UNIT_TO_MILLIS.minutes && ms % UNIT_TO_MILLIS.minutes === 0) {
    return formatIntervalLabel(ms / UNIT_TO_MILLIS.minutes, 'minutes');
  }
  return formatIntervalLabel(Math.max(1, Math.round(ms / 1000)), 'seconds');
}
