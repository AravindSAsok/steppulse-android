import React from 'react';
import { formatIntervalLabel, IntervalUnit } from '../lib/reminderConfig';

interface ReminderCardProps {
  active: boolean;
  intervalValue: number;
  intervalUnit: IntervalUnit;
  intervalMs: number;
  remainingMs: number;
  nextTriggerAt: number | null;
}

function formatCountdown(ms: number, intervalMs: number): string {
  const totalSeconds = Math.max(0, Math.ceil(ms / 1000));
  if (intervalMs >= 3_600_000) {
    const hours = Math.floor(totalSeconds / 3600);
    const minutes = Math.floor((totalSeconds % 3600) / 60);
    const seconds = totalSeconds % 60;
    return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
  }
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
}

function formatNextTime(epochMs: number, intervalMs: number): string {
  return new Date(epochMs).toLocaleTimeString([], {
    hour: 'numeric',
    minute: '2-digit',
    ...(intervalMs < 60_000 ? { second: '2-digit' } : {}),
  });
}

const RING_RADIUS = 88;
const RING_CIRCUMFERENCE = 2 * Math.PI * RING_RADIUS;

export const ReminderCard: React.FC<ReminderCardProps> = ({
  active,
  intervalValue,
  intervalUnit,
  intervalMs,
  remainingMs,
  nextTriggerAt,
}) => {
  const clampedRemaining = Math.min(intervalMs, Math.max(0, remainingMs));
  const progress = active && intervalMs > 0 ? 1 - clampedRemaining / intervalMs : 0;
  const strokeDashoffset = RING_CIRCUMFERENCE * (1 - progress);
  const intervalText = formatIntervalLabel(intervalValue, intervalUnit);

  return (
    <section
      aria-label="Walking reminder schedule"
      className="w-full rounded-3xl bg-white border border-rose-border px-7 py-8 sm:px-9 sm:py-10 flex flex-col items-center text-center shadow-[0_14px_38px_-24px_rgba(143,23,63,0.32)]"
    >
      <div className="relative w-52 h-52 sm:w-56 sm:h-56 flex items-center justify-center">
        <svg
          className="absolute inset-0 w-full h-full -rotate-90"
          viewBox="0 0 200 200"
          aria-hidden="true"
        >
          <circle
            cx="100"
            cy="100"
            r={RING_RADIUS}
            fill="none"
            stroke="#FCE4EC"
            strokeWidth="8"
          />
          <circle
            cx="100"
            cy="100"
            r={RING_RADIUS}
            fill="none"
            stroke="#E83E70"
            strokeWidth="8"
            strokeLinecap="round"
            strokeDasharray={RING_CIRCUMFERENCE}
            strokeDashoffset={active ? strokeDashoffset : RING_CIRCUMFERENCE}
            className="transition-[stroke-dashoffset] duration-200 ease-out motion-reduce:transition-none"
          />
        </svg>

        <div className="relative flex flex-col items-center justify-center px-4">
          {active ? (
            <>
              <span
                className={`font-mono font-semibold leading-none tracking-tight text-pulse tabular-nums ${
                  intervalMs >= 3_600_000
                    ? 'text-[30px] sm:text-[32px]'
                    : 'text-[42px] sm:text-[46px]'
                }`}
                aria-live="off"
              >
                {formatCountdown(clampedRemaining, intervalMs)}
              </span>
              <span className="mt-2.5 text-xs font-medium tracking-[0.04em] text-berry-muted">
                Until next walk
              </span>
            </>
          ) : (
            <>
              <span className="text-[60px] font-bold leading-none tracking-tight text-pulse tabular-nums">
                {intervalValue}
              </span>
              <span className="mt-2 text-xs font-medium tracking-[0.05em] text-berry-muted">
                {intervalValue === 1 ? intervalUnit.slice(0, -1) : intervalUnit} between walks
              </span>
            </>
          )}
        </div>
      </div>

      <p className="mt-6 max-w-[30ch] text-[15px] leading-relaxed text-berry-body">
        A gentle reminder to stand up, stretch, and take a short walk.
      </p>

      <div className="mt-3 flex flex-wrap items-center justify-center gap-x-2 gap-y-1 text-[13px] font-medium text-berry-muted tabular-nums">
        <span>Every {intervalText}</span>
        {active && nextTriggerAt !== null && (
          <>
            <span aria-hidden="true">·</span>
            <span>Next at {formatNextTime(nextTriggerAt, intervalMs)}</span>
          </>
        )}
      </div>
    </section>
  );
};
