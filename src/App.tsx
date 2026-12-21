import React from 'react';
import { ActiveReminderBanner } from './components/ActiveReminderBanner';
import { IntervalSettings } from './components/IntervalSettings';
import { ReminderCard } from './components/ReminderCard';
import { StepPulseIcon } from './components/StepPulseIcon';
import { Toast } from './components/Toast';
import { useReminderSchedule } from './hooks/useReminderSchedule';
import { formatIntervalLabel } from './lib/reminderConfig';

export const App: React.FC = () => {
  const {
    remindersActive,
    intervalValue,
    intervalUnit,
    intervalMs,
    nextTriggerAt,
    activeNotification,
    remainingMs,
    isStarting,
    permission,
    toast,
    startReminders,
    stopReminders,
    applyInterval,
    sendTestNotification,
    silenceCurrentNotification,
  } = useReminderSchedule();

  const intervalLabel = formatIntervalLabel(intervalValue, intervalUnit);

  return (
    <div className="min-h-dvh w-full bg-blush text-berry flex flex-col justify-center">
      <main className="w-full max-w-4xl mx-auto px-6 py-10 sm:px-10 sm:py-12 lg:py-14 flex flex-col gap-7">
        {activeNotification && (
          <ActiveReminderBanner
            notification={activeNotification}
            intervalLabel={intervalLabel}
            onSilence={silenceCurrentNotification}
          />
        )}

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-center">
          {/* Desktop left column / mobile header + actions */}
          <div className="lg:col-span-6 flex flex-col items-center lg:items-start text-center lg:text-left">
            <StepPulseIcon className="w-14 h-14 mb-4" />

            <h1 className="text-[clamp(2.15rem,4vw,3.15rem)] font-bold tracking-tight leading-[1.1] text-berry [text-wrap:balance]">
              StepPulse
            </h1>

            <p className="mt-2.5 text-[16px] sm:text-[17px] text-berry-muted leading-relaxed">
              A little movement, a lot of love.
            </p>

            {/* Mobile card sits between subtitle and controls, mirroring MainActivity.kt */}
            <div className="w-full max-w-sm mt-8 mb-7 lg:hidden">
              <ReminderCard
                active={remindersActive}
                intervalValue={intervalValue}
                intervalUnit={intervalUnit}
                intervalMs={intervalMs}
                remainingMs={remainingMs}
                nextTriggerAt={nextTriggerAt}
              />
            </div>

            <div className="mt-1 lg:mt-8 flex items-center justify-center lg:justify-start gap-2.5 text-[15px] font-semibold text-berry">
              <span
                aria-hidden="true"
                className="text-base leading-none text-pulse"
              >
                {remindersActive ? '●' : '○'}
              </span>
              <span>
                {remindersActive
                  ? 'Your walking reminders are ON'
                  : 'Ready when you are'}
              </span>
            </div>

            <div className="mt-5 w-full max-w-sm flex flex-col gap-3">
              <button
                type="button"
                onClick={startReminders}
                disabled={remindersActive || isStarting}
                className="w-full min-h-[56px] px-6 py-3.5 rounded-xl bg-pulse-cta hover:bg-pulse-cta-hover active:scale-[0.99] text-white text-[15px] font-semibold tracking-[0.04em] transition-all duration-150 ease-out cursor-pointer disabled:opacity-55 disabled:cursor-not-allowed disabled:hover:bg-pulse-cta disabled:active:scale-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-berry"
              >
                START MY DAY
              </button>

              <button
                type="button"
                onClick={stopReminders}
                disabled={!remindersActive}
                className="w-full min-h-[52px] px-6 py-3 rounded-xl bg-rose-soft hover:bg-[#FFC2D5] active:scale-[0.99] text-berry text-[15px] font-semibold transition-all duration-150 ease-out cursor-pointer disabled:opacity-55 disabled:cursor-not-allowed disabled:hover:bg-rose-soft disabled:active:scale-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-berry"
              >
                Stop reminders
              </button>
            </div>

            <p className="mt-5 max-w-sm text-[13px] leading-relaxed text-berry-muted">
              Silencing a notification won&apos;t stop your next reminder. ❤️
            </p>
          </div>

          {/* Desktop focal reminder card */}
          <div className="hidden lg:flex lg:col-span-6 justify-end">
            <div className="w-full max-w-md">
              <ReminderCard
                active={remindersActive}
                intervalValue={intervalValue}
                intervalUnit={intervalUnit}
                intervalMs={intervalMs}
                remainingMs={remainingMs}
                nextTriggerAt={nextTriggerAt}
              />
            </div>
          </div>
        </div>

        <IntervalSettings
          intervalValue={intervalValue}
          intervalUnit={intervalUnit}
          remindersActive={remindersActive}
          permission={permission}
          onSaveInterval={applyInterval}
          onSendTestNotification={sendTestNotification}
        />
      </main>

      <Toast toast={toast} />
    </div>
  );
};

export default App;
