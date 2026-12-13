import React from 'react';
import { CheckCircle2, MailCheck, MailWarning, RefreshCw, ShieldAlert, UserCheck, UserX } from 'lucide-react';
import { Badge, Button, Modal, StatusBadge } from '../ui/UI';

export function EmailDeliveryBadge({ status }) {
  if (status === 'SENT') {
    return (
      <Badge variant="emerald">
        <MailCheck className="h-3 w-3" /> Email Sent
      </Badge>
    );
  }
  if (status === 'FAILED') {
    return (
      <Badge variant="red">
        <MailWarning className="h-3 w-3" /> Delivery Failed
      </Badge>
    );
  }
  return <Badge variant="neutral">{status || 'Pending'}</Badge>;
}

export function AccountResultModal({
  account,
  roleLabel,
  codeValue,
  onClose,
  onResend,
  onActivate,
  onRequestDeactivate,
  resending = false,
}) {
  if (!account) return null;

  return (
    <Modal
      open={Boolean(account)}
      onClose={onClose}
      title={`${roleLabel} Account Summary`}
      subtitle={`Registration ID: ${codeValue}`}
      size="md"
    >
      <div className="space-y-4 text-sm">
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50/70 dark:bg-slate-900/50 p-4">
          <div>
            <span className="text-xs text-slate-400 block">Full Name</span>
            <strong className="text-slate-900 dark:text-white">{account.fullName}</strong>
          </div>
          <div>
            <span className="text-xs text-slate-400 block">Registration ID</span>
            <strong className="font-mono text-blue-700 dark:text-blue-400">{codeValue}</strong>
          </div>
          <div>
            <span className="text-xs text-slate-400 block">Registered Email</span>
            <strong className="break-all">{account.email}</strong>
          </div>
          <div>
            <span className="text-xs text-slate-400 block">Role</span>
            <strong>{roleLabel.toUpperCase()}</strong>
          </div>
          <div>
            <span className="text-xs text-slate-400 block">Account Status</span>
            <div className="mt-1">
              <StatusBadge status={account.accountStatus} />
            </div>
          </div>
          <div>
            <span className="text-xs text-slate-400 block">Created At</span>
            <strong>{account.createdAt ? new Date(account.createdAt).toLocaleString() : 'Just now'}</strong>
          </div>
          <div className="sm:col-span-2">
            <span className="text-xs text-slate-400 block mb-1">Email Delivery Status</span>
            <div className="flex flex-wrap items-center gap-2">
              <EmailDeliveryBadge status={account.emailDeliveryStatus} />
              {account.mustChangePassword && (
                <Badge variant="amber">Must Change Password (24h Temp Expiry)</Badge>
              )}
            </div>
            {account.emailDeliveryStatus === 'FAILED' && account.emailDeliveryError && (
              <div className="mt-2 rounded-lg border border-red-200 bg-red-50 dark:border-red-800 dark:bg-red-950/40 px-3 py-2 text-xs text-red-700 dark:text-red-300 flex items-start gap-2">
                <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
                <span>{account.emailDeliveryError}</span>
              </div>
            )}
          </div>
        </div>

        <p className="text-xs text-slate-500">
          For security, temporary passwords are never stored or displayed in the Admin panel. Use <strong>Resend Temporary Password</strong> to generate a new 24-hour password and invalidate any previous temporary password.
        </p>

        <div className="flex flex-wrap items-center justify-end gap-2 pt-2 border-t border-slate-100 dark:border-slate-800">
          <Button variant="secondary" size="sm" onClick={onResend} loading={resending}>
            <RefreshCw className="h-3.5 w-3.5" /> Resend Temporary Password
          </Button>
          {account.accountStatus !== 'ACTIVE' ? (
            <Button theme="faculty" size="sm" onClick={onActivate}>
              <UserCheck className="h-3.5 w-3.5" /> Activate Account
            </Button>
          ) : (
            <Button variant="danger" size="sm" onClick={onRequestDeactivate}>
              <UserX className="h-3.5 w-3.5" /> Deactivate Account
            </Button>
          )}
          <Button variant="secondary" size="sm" onClick={onClose}>
            <CheckCircle2 className="h-3.5 w-3.5" /> Done
          </Button>
        </div>
      </div>
    </Modal>
  );
}
