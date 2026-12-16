import React, { useCallback, useEffect, useRef, useState } from 'react';
import { RefreshCw, ShieldAlert, ShieldCheck, WifiOff } from 'lucide-react';
import { getApiBaseUrl, setApiBaseUrlOverride } from '../../api/client';

const TURNSTILE_SCRIPT_ID = 'cf-turnstile-script';
const TURNSTILE_CALLBACK_NAME = '__smartAttendOnTurnstileLoad';

export function TurnstileWidget({
  siteKey,
  enabled,
  loading = false,
  wakeupStatus = '',
  configError = '',
  diagnostic = null,
  onRetryConfig,
  onTokenChange,
  resetSignal = 0,
}) {
  const containerRef = useRef(null);
  const widgetIdRef = useRef(null);
  const [widgetError, setWidgetError] = useState('');
  const [scriptFailed, setScriptFailed] = useState(false);
  const [retryCount, setRetryCount] = useState(0);
  const [editingServer, setEditingServer] = useState(false);
  const [serverInput, setServerInput] = useState(() => getApiBaseUrl());

  const renderWidget = useCallback(() => {
    if (!containerRef.current || !window.turnstile?.render || !siteKey) return;

    if (widgetIdRef.current !== null && window.turnstile?.remove) {
      try {
        window.turnstile.remove(widgetIdRef.current);
      } catch {
        // Ignore cleanup errors
      }
      widgetIdRef.current = null;
    }

    containerRef.current.innerHTML = '';
    setWidgetError('');
    setScriptFailed(false);

    try {
      widgetIdRef.current = window.turnstile.render(containerRef.current, {
        sitekey: siteKey,
        theme: 'light',
        size: 'flexible',
        callback: (token) => {
          setWidgetError('');
          onTokenChange(token || '');
        },
        'expired-callback': () => {
          onTokenChange('');
          setWidgetError('Verification expired. Please verify again.');
        },
        'timeout-callback': () => {
          onTokenChange('');
          setWidgetError('Verification timed out. Please retry.');
        },
        'error-callback': (code) => {
          onTokenChange('');
          const codeStr = String(code || '');
          if (codeStr === '110200') {
            setWidgetError(
              `Turnstile domain mismatch (110200): authorize "${window.location.hostname}" in your Cloudflare Turnstile widget Hostname Management.`
            );
          } else {
            setWidgetError(
              codeStr
                ? `Verification failed (${codeStr}). Tap Retry to reload CAPTCHA.`
                : 'Verification could not complete. Please retry.'
            );
          }
          return true;
        },
      });
    } catch {
      setWidgetError('Unable to initialize security verification widget.');
    }
  }, [siteKey, onTokenChange]);

  useEffect(() => {
    if (loading || !enabled || !siteKey) return undefined;

    let cancelled = false;
    setScriptFailed(false);

    const safeRender = () => {
      if (!cancelled && window.turnstile?.render) {
        renderWidget();
        return true;
      }
      return false;
    };

    if (!safeRender()) {
      window[TURNSTILE_CALLBACK_NAME] = () => safeRender();

      let script = document.getElementById(TURNSTILE_SCRIPT_ID);
      if (!script || retryCount > 0) {
        if (script) script.remove();
        script = document.createElement('script');
        script.id = TURNSTILE_SCRIPT_ID;
        script.src = `https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit&onload=${TURNSTILE_CALLBACK_NAME}`;
        script.async = true;
        script.defer = true;
        document.head.appendChild(script);
      }

      const handleLoad = () => safeRender();
      const handleError = () => {
        if (!cancelled) {
          setScriptFailed(true);
          onTokenChange('');
        }
      };

      script.addEventListener('load', handleLoad);
      script.addEventListener('error', handleError);

      let elapsed = 0;
      const pollTimer = setInterval(() => {
        elapsed += 150;
        if (safeRender() || elapsed >= 8000) {
          clearInterval(pollTimer);
        }
      }, 150);

      return () => {
        cancelled = true;
        clearInterval(pollTimer);
        script.removeEventListener('load', handleLoad);
        script.removeEventListener('error', handleError);
      };
    }

    return () => {
      cancelled = true;
      if (widgetIdRef.current !== null && window.turnstile?.remove) {
        try {
          window.turnstile.remove(widgetIdRef.current);
        } catch {
          // Ignore
        }
        widgetIdRef.current = null;
      }
    };
  }, [loading, enabled, siteKey, retryCount, renderWidget, onTokenChange]);

  useEffect(() => {
    if (resetSignal > 0 && widgetIdRef.current !== null && window.turnstile?.reset) {
      try {
        window.turnstile.reset(widgetIdRef.current);
        onTokenChange('');
      } catch {
        // Ignore
      }
    }
  }, [resetSignal, onTokenChange]);

  const handleManualRetry = () => {
    onTokenChange('');
    setWidgetError('');
    setScriptFailed(false);
    if (window.turnstile?.reset && widgetIdRef.current !== null) {
      try {
        window.turnstile.reset(widgetIdRef.current);
        return;
      } catch {
        // Fall through to full re-render
      }
    }
    setRetryCount((c) => c + 1);
  };

  const handleSaveServerUrl = (e) => {
    e.preventDefault();
    setApiBaseUrlOverride(serverInput);
    setEditingServer(false);
    onRetryConfig?.();
  };

  if (loading) {
    return (
      <div className="rounded-xl bg-white/95 px-4 py-3 border border-slate-200 min-h-[68px] flex items-center gap-3">
        <div className="h-4 w-4 animate-spin rounded-full border-2 border-[#1668E8] border-t-transparent shrink-0" />
        <span className="text-xs text-slate-600 font-medium">
          {wakeupStatus || 'Loading security verification...'}
        </span>
      </div>
    );
  }

  if (configError) {
    const currentEndpoint = getApiBaseUrl();
    const isLocalLanEndpoint = /^http:\/\/(localhost|127\.|10\.|192\.168\.|172\.)/i.test(currentEndpoint);
    return (
      <div className="rounded-xl border border-amber-400/50 bg-amber-950/75 px-4 py-3 text-xs text-amber-100 space-y-2.5">
        <div className="flex items-start gap-2.5">
          <WifiOff className="h-4 w-4 shrink-0 mt-0.5 text-amber-300" />
          <div className="min-w-0 flex-1 space-y-1">
            <p className="font-semibold">Unable to reach SMART ATTEND server</p>
            <p className="text-amber-200/90 break-all">
              Endpoint: <span className="font-mono">{diagnostic?.requestUrl || currentEndpoint}</span>
            </p>
            <p className="text-amber-200/80">
              {isLocalLanEndpoint
                ? 'Ensure your device and local backend server are on the same network and reachable.'
                : 'Render may still be waking up from sleep, or your network blocked the connection. Tap Retry Connection.'}
            </p>
            {diagnostic && (
              <div className="mt-1.5 rounded-lg bg-slate-950/55 border border-amber-300/20 px-2.5 py-2 font-mono text-[11px] text-amber-100/90 space-y-0.5 break-all">
                <div>Status: {diagnostic.status ?? 'NO_RESPONSE'} | Code: {diagnostic.code || 'NONE'} | Timeout: {diagnostic.timeoutMs ?? 'default'}ms</div>
                <div>Error: {diagnostic.networkError}</div>
                {diagnostic.errorResponse && <div>Response: {diagnostic.errorResponse}</div>}
              </div>
            )}
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {onRetryConfig && (
            <button
              type="button"
              onClick={onRetryConfig}
              className="inline-flex items-center gap-1 rounded-lg bg-white/15 px-2.5 py-1.5 font-semibold text-white hover:bg-white/25"
            >
              <RefreshCw className="h-3.5 w-3.5" /> Retry Connection
            </button>
          )}
          <button
            type="button"
            onClick={() => setEditingServer((v) => !v)}
            className="inline-flex items-center gap-1 rounded-lg border border-amber-300/35 px-2.5 py-1.5 font-semibold text-amber-200 hover:bg-white/10"
          >
            {editingServer ? 'Cancel' : 'Change Server URL'}
          </button>
        </div>

        {editingServer && (
          <form onSubmit={handleSaveServerUrl} className="flex items-center gap-2 pt-1">
            <input
              type="url"
              required
              value={serverInput}
              onChange={(e) => setServerInput(e.target.value)}
              placeholder="https://smart-attend-naya.onrender.com/api"
              className="flex-1 min-w-0 rounded-lg bg-white px-2.5 py-1.5 text-xs text-slate-900 focus:outline-none"
            />
            <button
              type="submit"
              className="rounded-lg bg-[#1668E8] px-3 py-1.5 font-semibold text-white hover:bg-[#1255C2] shrink-0"
            >
              Save
            </button>
          </form>
        )}
      </div>
    );
  }

  if (!enabled || !siteKey) {
    return (
      <div className="rounded-xl border border-amber-400/50 bg-amber-950/70 px-4 py-3 text-xs text-amber-100 flex items-start gap-2.5">
        <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5 text-amber-300" />
        <div>
          <p className="font-semibold">Human verification is temporarily unavailable</p>
          <p className="text-amber-200/85 mt-0.5">
            Please refresh or contact your University Administrator for assistance.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-2">
      <div className="rounded-xl bg-white px-2.5 sm:px-3 py-2 shadow-inner border border-slate-200 flex items-center justify-between gap-2 min-h-[68px] overflow-hidden">
        {scriptFailed ? (
          <div className="w-full flex items-center justify-between gap-2 py-1 text-xs text-red-700">
            <span>Unable to load Cloudflare Turnstile. Check internet connection.</span>
            <button
              type="button"
              onClick={handleManualRetry}
              className="inline-flex items-center gap-1 rounded-lg bg-slate-100 px-2.5 py-1.5 font-semibold text-slate-800 hover:bg-slate-200 shrink-0"
            >
              <RefreshCw className="h-3.5 w-3.5" /> Retry
            </button>
          </div>
        ) : (
          <>
            <div ref={containerRef} className="w-full min-h-[65px] flex items-center justify-center sm:justify-start" />
            <div className="hidden sm:flex items-center gap-1 text-[11px] text-slate-400 pr-1 shrink-0">
              <ShieldCheck className="h-3.5 w-3.5 text-blue-600" />
              <span>Protected</span>
            </div>
          </>
        )}
      </div>

      {widgetError && (
        <div className="rounded-lg border border-amber-400/40 bg-amber-950/75 px-3 py-2 text-xs text-amber-100 flex items-center justify-between gap-2">
          <span className="leading-snug">{widgetError}</span>
          <button
            type="button"
            onClick={handleManualRetry}
            className="inline-flex items-center gap-1 rounded-md bg-white/10 px-2 py-1 font-semibold text-white hover:bg-white/20 shrink-0"
          >
            <RefreshCw className="h-3 w-3" /> Retry
          </button>
        </div>
      )}
    </div>
  );
}
