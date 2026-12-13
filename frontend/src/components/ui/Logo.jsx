import React from 'react';
import smartAttendLogo from '../../assets/smartattend-logo.jpg';

export { smartAttendLogo };

/**
 * Renders the icon mark from the exact uploaded SMART ATTEND logo asset.
 * - mode="full": shows the full 1:1 left square area (preserving soft shadows on light/white surfaces).
 * - mode="badge": tightly frames the rounded blue emblem for compact navbars & dark sidebars.
 */
export function UploadedLogoIcon({ mode = 'badge', className = 'h-10 w-10' }) {
  if (mode === 'full') {
    return (
      <div className={`relative aspect-square overflow-hidden select-none ${className}`}>
        <img
          src={smartAttendLogo}
          alt="Smart attend logo"
          draggable={false}
          className="absolute left-0 top-0 h-full max-w-none pointer-events-none select-none"
          style={{ width: '300.293%' }}
        />
      </div>
    );
  }

  return (
    <div className={`relative aspect-square overflow-hidden rounded-xl shadow-sm select-none ${className}`}>
      <img
        src={smartAttendLogo}
        alt="Smart attend logo"
        draggable={false}
        className="absolute max-w-none pointer-events-none select-none"
        style={{
          width: '348.3%',
          height: 'auto',
          left: '-8.16%',
          top: '-6.12%',
        }}
      />
    </div>
  );
}

export function SmartAttendLogo({
  size = 'md',
  showUniversity = true,
  showTagline = false,
  darkText = false,
  variant = 'admin',
}) {
  const sizes = {
    sm: { box: 'h-8 w-8', title: 'text-[1.1rem]', sub: 'text-[10px]' },
    md: { box: 'h-10 w-10', title: 'text-[1.35rem]', sub: 'text-[11px]' },
    lg: { box: 'h-12 w-12', title: 'text-2xl sm:text-[1.75rem]', sub: 'text-xs' },
  }[size];

  const primaryWordColor =
    variant === 'faculty'
      ? 'text-emerald-500'
      : variant === 'student'
      ? 'text-violet-500'
      : 'text-[#1668E8] dark:text-blue-400';

  const secondaryWordColor = darkText
    ? 'text-slate-300'
    : 'text-slate-500 dark:text-slate-400';

  return (
    <div className="inline-flex items-center gap-2.5 select-none">
      <UploadedLogoIcon mode="badge" className={`${sizes.box} shrink-0`} />
      <div className="leading-tight">
        <div className={`font-display tracking-tight leading-none ${sizes.title}`}>
          <span className={`font-extrabold ${primaryWordColor}`}>Smart</span>{' '}
          <span className={`font-light ${secondaryWordColor}`}>attend</span>
        </div>
        {showTagline && (
          <div className={`${sizes.sub} font-light tracking-wide mt-0.5 ${secondaryWordColor}`}>
            Learn. Attend. Succeed.
          </div>
        )}
        {!showTagline && showUniversity && (
          <div className={`${sizes.sub} font-medium mt-0.5 ${darkText ? 'text-slate-300' : 'text-slate-500 dark:text-slate-400'}`}>
            Kishkinda University, Ballari
          </div>
        )}
      </div>
    </div>
  );
}
