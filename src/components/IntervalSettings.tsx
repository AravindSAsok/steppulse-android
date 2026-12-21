import React, { useEffect, useState } from 'react';
import {
  formatIntervalLabel,
  INTERVAL_PRESETS,
  IntervalUnit,
  UNIT_LABELS,
  validateIntervalInput,
} from '../lib/reminderConfig';
import { NotificationPermissionState } from '../lib/notifications';

interface IntervalSettingsProps {
  intervalValue: number;
  intervalUnit: IntervalUnit;
  remindersActive: boolean;
  permission: NotificationPermissionState;
  onSaveInterval: (value: number, unit: IntervalUnit) => void;
  onSendTestNotification: () => void;
}

export const IntervalSettings: React.FC<IntervalSettingsProps> = ({
  intervalValue,
  intervalUnit,
  remindersActive,
  permission,
  onSaveInterval,
  onSendTestNotification,
}) => {
  const [draftValue, setDraftValue] = useState(String(intervalValue));
  const [draftUnit, setDraftUnit] = useState<IntervalUnit>(intervalUnit);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setDraftValue(String(intervalValue));
    setDraftUnit(intervalUnit);
    setError(null);
  }, [intervalValue, intervalUnit]);

  const currentLabel = formatIntervalLabel(intervalValue, intervalUnit);

  const handlePresetClick = (value: number, unit: IntervalUnit) => {
    setDraftValue(String(value));
    setDraftUnit(unit);
    setError(null);
    onSaveInterval(value, unit);
  };

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    const result = validateIntervalInput(draftValue, draftUnit);
    if (!result.ok) {
      setError(result.error);
      return;
    }
    setError(null);
    onSaveInterval(result.value, result.unit);
  };

  const isDirty = draftValue.trim() !== String(intervalValue) || draftUnit !== intervalUnit;

  return (
    <section
      aria-labelledby="interval-settings-heading"
      className="w-full rounded-3xl bg-white border border-rose-border px-6 py-6 sm:px-8 sm:py-7 shadow-[0_14px_38px_-24px_rgba(143,23,63,0.28)]"
    >
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h2
          id="interval-settings-heading"
          className="text-lg font-bold text-berry tracking-tight"
        >
          Notification interval
        </h2>
        <span className="text-[13px] font-medium text-berry-muted tabular-nums">
          Active setting: every {currentLabel}
        </span>
      </div>

      <div className="mt-4 flex flex-wrap gap-2" role="group" aria-label="Quick interval presets">
        {INTERVAL_PRESETS.map((preset) => {
          const isSelected =
            preset.value === intervalValue && preset.unit === intervalUnit;
          return (
            <button
              key={preset.label}
              type="button"
              aria-pressed={isSelected}
              onClick={() => handlePresetClick(preset.value, preset.unit)}
              className={`min-h-[40px] px-3.5 py-2 rounded-xl text-[13px] font-semibold tabular-nums transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-berry whitespace-nowrap ${
                isSelected
                  ? 'bg-pulse-cta text-white'
                  : 'bg-blush text-berry hover:bg-rose-soft'
              }`}
            >
              {preset.label}
            </button>
          );
        })}
      </div>

      <form
        onSubmit={handleSubmit}
        noValidate
        className="mt-5 pt-5 border-t border-rose-border/70 flex flex-col gap-4"
      >
        <div className="flex flex-col sm:flex-row sm:items-end gap-3">
          <label className="flex flex-col gap-1.5 flex-1 min-w-0">
            <span className="text-[13px] font-semibold text-berry">
              Remind me every
            </span>
            <input
              type="number"
              inputMode="numeric"
              min={1}
              step={1}
              value={draftValue}
              onChange={(event) => {
                setDraftValue(event.target.value);
                if (error) setError(null);
              }}
              aria-invalid={Boolean(error)}
              aria-describedby={error ? 'interval-error' : undefined}
              placeholder="e.g. 10"
              className="min-h-[48px] w-full rounded-xl bg-blush px-4 text-[16px] font-semibold text-berry font-mono tabular-nums border border-rose-border focus:outline-2 focus:outline-offset-1 focus:outline-pulse-cta"
            />
          </label>

          <label className="flex flex-col gap-1.5 sm:w-40">
            <span className="text-[13px] font-semibold text-berry">Unit</span>
            <select
              value={draftUnit}
              onChange={(event) => {
                setDraftUnit(event.target.value as IntervalUnit);
                if (error) setError(null);
              }}
              className="min-h-[48px] w-full rounded-xl bg-blush px-4 text-[15px] font-semibold text-berry border border-rose-border focus:outline-2 focus:outline-offset-1 focus:outline-pulse-cta cursor-pointer"
            >
              {(['seconds', 'minutes', 'hours'] as IntervalUnit[]).map((unit) => (
                <option key={unit} value={unit}>
                  {UNIT_LABELS[unit]}
                </option>
              ))}
            </select>
          </label>

          <button
            type="submit"
            className="min-h-[48px] px-6 py-3 rounded-xl bg-pulse-cta hover:bg-pulse-cta-hover active:scale-[0.99] text-white text-sm font-semibold transition-all duration-150 ease-out cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-berry whitespace-nowrap"
          >
            {isDirty || !remindersActive ? 'Save Interval' : 'Update Schedule'}
          </button>
        </div>

        {error && (
          <p id="interval-error" role="alert" className="text-[13px] font-medium text-[#A3163D]">
            {error}
          </p>
        )}

        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 pt-1">
          <p className="text-[13px] leading-relaxed text-berry-muted">
            {permission === 'denied'
              ? 'Browser notifications are blocked in site settings. In-app alerts and vibration still run while this tab is open.'
              : permission === 'unsupported'
                ? 'This browser does not support system notifications. In-app alerts run while this tab is open.'
                : 'Short intervals like 10 seconds run accurately while this tab stays open. Browsers may throttle background tabs.'}
          </p>

          <button
            type="button"
            onClick={onSendTestNotification}
            className="shrink-0 min-h-[44px] px-5 py-2.5 rounded-xl bg-rose-soft hover:bg-[#FFC2D5] active:scale-[0.99] text-berry text-sm font-semibold transition-all duration-150 ease-out cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-berry whitespace-nowrap"
          >
            Send Test Notification
          </button>
        </div>
      </form>
    </section>
  );
};
