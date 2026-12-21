import React from 'react';
import { ToastMessage } from '../hooks/useReminderSchedule';

interface ToastProps {
  toast: ToastMessage | null;
}

export const Toast: React.FC<ToastProps> = ({ toast }) => {
  if (!toast) return null;

  return (
    <div
      key={toast.id}
      role="status"
      aria-live="polite"
      className="fixed bottom-6 left-1/2 -translate-x-1/2 z-50 max-w-[calc(100vw-2rem)] rounded-xl bg-berry px-5 py-3 text-center text-sm font-medium text-white shadow-[0_12px_28px_-10px_rgba(143,23,63,0.55)]"
    >
      {toast.text}
    </div>
  );
};
