import React from 'react';

interface StepPulseIconProps {
  className?: string;
}

export const StepPulseIcon: React.FC<StepPulseIconProps> = ({ className = 'w-12 h-12' }) => (
  <svg
    xmlns="http://www.w3.org/2000/svg"
    viewBox="0 0 48 48"
    className={className}
    aria-hidden="true"
  >
    <path fill="#E83E70" d="M24,2A22,22 0,1 0,24 46A22,22 0,1 0,24 2" />
    <path
      fill="#FFFFFF"
      d="M9,25h8l4,-9 6,17 4,-8h8v3h-10l-2,4 -6,-16 -3,12h-9z"
    />
  </svg>
);
