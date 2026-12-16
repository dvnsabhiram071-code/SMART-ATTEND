import React from 'react';
import { motion } from 'framer-motion';
import { Inbox, X } from 'lucide-react';

export function Card({ children, className = '', hover = false }) {
  return (
    <div
      className={`rounded-2xl border border-slate-200/80 bg-white dark:border-slate-800 dark:bg-slate-900 shadow-card ${
        hover ? 'transition-all duration-200 hover:shadow-elevated hover:-translate-y-0.5' : ''
      } ${className}`}
    >
      {children}
    </div>
  );
}

export function StatCard({ title, value, subtitle, icon: Icon, trend, accent = 'blue' }) {
  const accents = {
    blue: 'bg-blue-50 text-blue-700 dark:bg-blue-950/60 dark:text-blue-300',
    navy: 'bg-slate-100 text-slate-800 dark:bg-slate-800 dark:text-slate-200',
    emerald: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300',
    violet: 'bg-violet-50 text-violet-700 dark:bg-violet-950/60 dark:text-violet-300',
    amber: 'bg-amber-50 text-amber-700 dark:bg-amber-950/60 dark:text-amber-300',
    red: 'bg-red-50 text-red-700 dark:bg-red-950/60 dark:text-red-300',
  }[accent] || 'bg-blue-50 text-blue-700';

  return (
    <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.25 }}>
      <Card hover className="p-5">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 truncate">
              {title}
            </p>
            <p className="mt-2 font-display text-2xl font-bold text-slate-900 dark:text-white tracking-tight">
              {value}
            </p>
            {subtitle && (
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400 truncate">{subtitle}</p>
            )}
          </div>
          {Icon && (
            <div className={`h-11 w-11 rounded-xl flex items-center justify-center shrink-0 ${accents}`}>
              <Icon className="h-5 w-5" />
            </div>
          )}
        </div>
        {trend && (
          <div className="mt-3 pt-3 border-t border-slate-100 dark:border-slate-800 text-xs font-medium text-slate-600 dark:text-slate-300">
            {trend}
          </div>
        )}
      </Card>
    </motion.div>
  );
}

export function Badge({ children, variant = 'neutral', className = '' }) {
  const styles = {
    neutral: 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300',
    blue: 'bg-blue-50 text-blue-700 border border-blue-200/70 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-800',
    emerald: 'bg-emerald-50 text-emerald-700 border border-emerald-200/70 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800',
    violet: 'bg-violet-50 text-violet-700 border border-violet-200/70 dark:bg-violet-950/60 dark:text-violet-300 dark:border-violet-800',
    amber: 'bg-amber-50 text-amber-700 border border-amber-200/70 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800',
    red: 'bg-red-50 text-red-700 border border-red-200/70 dark:bg-red-950/60 dark:text-red-300 dark:border-red-800',
  }[variant] || 'bg-slate-100 text-slate-700';

  return (
    <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold ${styles} ${className}`}>
      {children}
    </span>
  );
}

export function StatusBadge({ status }) {
  const map = {
    ACTIVE: { label: 'Active', variant: 'emerald' },
    PENDING_ACTIVATION: { label: 'Pending Activation', variant: 'amber' },
    INACTIVE: { label: 'Inactive', variant: 'neutral' },
    LOCKED: { label: 'Locked', variant: 'red' },
    PRESENT: { label: 'Present', variant: 'emerald' },
    ABSENT: { label: 'Absent', variant: 'red' },
    LATE: { label: 'Late', variant: 'amber' },
    EXCUSED: { label: 'Excused', variant: 'blue' },
    GOOD: { label: 'Good (>=75%)', variant: 'emerald' },
    LOW: { label: 'Below 75%', variant: 'red' },
    PENDING: { label: 'Pending', variant: 'amber' },
    APPROVED: { label: 'Approved', variant: 'emerald' },
    REJECTED: { label: 'Rejected', variant: 'red' },
  };
  const cfg = map[status] || { label: status, variant: 'neutral' };
  return <Badge variant={cfg.variant}>{cfg.label}</Badge>;
}

export function Button({
  children,
  variant = 'primary',
  theme = 'admin',
  size = 'md',
  className = '',
  loading = false,
  ...props
}) {
  const primaryColors = {
    admin: 'bg-blue-700 hover:bg-blue-800 text-white focus:ring-blue-500',
    faculty: 'bg-emerald-600 hover:bg-emerald-700 text-white focus:ring-emerald-500',
    student: 'bg-violet-600 hover:bg-violet-700 text-white focus:ring-violet-500',
    navy: 'bg-slate-900 hover:bg-slate-800 text-white focus:ring-slate-500',
  }[theme];

  const variants = {
    primary: `${primaryColors} shadow-sm`,
    secondary: 'bg-white hover:bg-slate-50 text-slate-700 border border-slate-300 dark:bg-slate-800 dark:text-slate-200 dark:border-slate-700 dark:hover:bg-slate-700',
    danger: 'bg-red-600 hover:bg-red-700 text-white focus:ring-red-500',
    ghost: 'hover:bg-slate-100 text-slate-700 dark:hover:bg-slate-800 dark:text-slate-200',
  }[variant];

  const sizes = {
    sm: 'px-3 py-1.5 text-xs rounded-lg',
    md: 'px-4 py-2 text-sm rounded-xl',
    lg: 'px-5 py-2.5 text-sm rounded-xl',
  }[size];

  return (
    <button
      disabled={loading || props.disabled}
      className={`inline-flex items-center justify-center gap-2 font-semibold transition-all focus:outline-none focus:ring-2 focus:ring-offset-1 disabled:opacity-50 disabled:cursor-not-allowed ${variants} ${sizes} ${className}`}
      {...props}
    >
      {loading && (
        <span className="h-4 w-4 animate-spin rounded-full border-2 border-current border-t-transparent" />
      )}
      {children}
    </button>
  );
}

export function PageHeader({ title, subtitle, actions }) {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-6">
      <div>
        <h1 className="font-display text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
          {title}
        </h1>
        {subtitle && (
          <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">{subtitle}</p>
        )}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2.5">{actions}</div>}
    </div>
  );
}

export function Skeleton({ className = 'h-6 w-full' }) {
  return <div className={`animate-pulse rounded-lg bg-slate-200/80 dark:bg-slate-800 ${className}`} />;
}

export function EmptyState({ icon: Icon = Inbox, title = 'No records found', description = 'Try adjusting your filters or adding a new entry.', action }) {
  return (
    <div className="flex flex-col items-center justify-center py-12 px-4 text-center">
      <div className="h-12 w-12 rounded-2xl bg-slate-100 dark:bg-slate-800 flex items-center justify-center text-slate-400 mb-3">
        <Icon className="h-6 w-6" />
      </div>
      <h3 className="text-sm font-semibold text-slate-900 dark:text-white">{title}</h3>
      <p className="mt-1 text-xs text-slate-500 dark:text-slate-400 max-w-sm">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ConnectionErrorState({
  title = 'Unable to load portal data',
  message = 'The SMART-ATTEND server could not be reached right now.',
  onRetry,
  theme = 'admin',
}) {
  return (
    <Card className="p-6 sm:p-8 max-w-lg mx-auto my-8 text-center space-y-4">
      <div className="mx-auto h-12 w-12 rounded-2xl bg-amber-50 dark:bg-amber-950/50 border border-amber-200 dark:border-amber-800 flex items-center justify-center text-amber-600 dark:text-amber-400">
        <Inbox className="h-6 w-6" />
      </div>
      <div className="space-y-1.5">
        <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">{title}</h2>
        <p className="text-xs sm:text-sm text-slate-500 dark:text-slate-400 leading-relaxed">{message}</p>
      </div>
      {onRetry && (
        <div className="pt-1">
          <Button theme={theme} onClick={onRetry}>
            Retry Loading
          </Button>
        </div>
      )}
    </Card>
  );
}

export function Modal({ open, onClose, title, subtitle, children, size = 'md' }) {
  if (!open) return null;
  const maxW = { sm: 'max-w-md', md: 'max-w-lg', lg: 'max-w-2xl', xl: 'max-w-4xl' }[size];
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/50 backdrop-blur-sm">
      <motion.div
        initial={{ opacity: 0, scale: 0.96, y: 8 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        className={`w-full ${maxW} rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-elevated overflow-hidden max-h-[90dvh] flex flex-col`}
      >
        <div className="flex items-start justify-between gap-4 px-4 sm:px-6 py-4 border-b border-slate-100 dark:border-slate-800">
          <div className="min-w-0">
            <h2 className="font-display text-base sm:text-lg font-bold text-slate-900 dark:text-white">{title}</h2>
            {subtitle && <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">{subtitle}</p>}
          </div>
          <button
            type="button"
            aria-label="Close modal"
            onClick={onClose}
            className="rounded-lg p-1.5 text-slate-400 hover:text-slate-600 hover:bg-slate-100 dark:hover:bg-slate-800 shrink-0"
          >
            <X className="h-5 w-5" />
          </button>
        </div>
        <div className="p-4 sm:p-6 overflow-y-auto">{children}</div>
      </motion.div>
    </div>
  );
}

export const Input = React.forwardRef(function Input(
  { label, error, className = '', ...props },
  ref
) {
  return (
    <div className="space-y-1.5">
      {label && (
        <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
          {label}
        </label>
      )}
      <input
        ref={ref}
        className={`w-full rounded-xl border ${
          error ? 'border-red-400 focus:ring-red-500' : 'border-slate-300 dark:border-slate-700 focus:ring-blue-500'
        } bg-white dark:bg-slate-800/80 px-3.5 py-2 text-sm text-slate-900 dark:text-white placeholder:text-slate-400 focus:outline-none focus:ring-2 ${className}`}
        {...props}
      />
      {error && <p className="text-xs text-red-600 dark:text-red-400">{error}</p>}
    </div>
  );
});

export const Select = React.forwardRef(function Select(
  { label, error, children, className = '', ...props },
  ref
) {
  return (
    <div className="space-y-1.5">
      {label && (
        <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
          {label}
        </label>
      )}
      <select
        ref={ref}
        className={`w-full rounded-xl border ${
          error ? 'border-red-400 focus:ring-red-500' : 'border-slate-300 dark:border-slate-700 focus:ring-blue-500'
        } bg-white dark:bg-slate-800/80 px-3.5 py-2 text-sm text-slate-900 dark:text-white focus:outline-none focus:ring-2 ${className}`}
        {...props}
      >
        {children}
      </select>
      {error && <p className="text-xs text-red-600 dark:text-red-400">{error}</p>}
    </div>
  );
});
