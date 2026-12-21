import React from 'react';
import { ActiveNotificationState } from '../lib/storage';

interface ActiveReminderBannerProps {
  notification: ActiveNotificationState;
  intervalLabel: string;
  onSilence: () => void;
}

export const ActiveReminderBanner: React.FC<ActiveReminderBannerProps> = ({
  notification,
  intervalLabel,
  onSilence,
}) => {
  const firedTime = new Date(notification.firedAt).toLocaleTimeString([], {
    hour: 'numeric',
    minute: '2-digit',
    second: '2-digit',
  });

  return (
    <div
      role="alert"
      aria-live="assertive"
      className="w-full rounded-2xl bg-white border border-pulse/40 px-6 py-5 sm:px-7 sm:py-5 shadow-[0_12px_32px_-20px_rgba(232,62,112,0.45)] flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4"
    >
      <div className="min-w-0">
        <div className="flex flex-wrap items-center gap-x-2.5 gap-y-1">
          <h2 className="text-[17px] font-bold text-berry leading-snug">
            {notification.isTest ? 'Test notification' : '🚶 Time to move!'}
          </h2>
          <span className="text-xs text-berry-muted tabular-nums" aria-hidden="true">
            ·
          </span>
          <span className="text-xs font-medium text-berry-muted tabular-nums">
            {firedTime}
          </span>
        </div>
        <p className="mt-1.5 text-[15px] font-medium text-berry-body leading-relaxed">
          {notification.quote}
        </p>
        <p className="mt-1 text-[13px] text-berry-muted">
          {notification.isTest
            ? `Your active schedule is unchanged (every ${intervalLabel}).`
            : `Take a short walk. Your next reminder is in ${intervalLabel}.`}
        </p>
      </div>

      <button
        type="button"
        onClick={onSilence}
        className="shrink-0 min-h-[44px] px-5 py-2.5 rounded-xl bg-rose-soft hover:bg-[#FFC2D5] active:scale-[0.98] text-berry text-sm font-semibold transition-all duration-150 ease-out cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-berry whitespace-nowrap"
      >
        Silence vibration
      </button>
    </div>
  );
};
