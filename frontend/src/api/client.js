import axios from 'axios';

const API_URL_STORAGE_KEY = 'smartattend_api_url';
const PRODUCTION_RENDER_API_URL = 'https://smart-attend-naya.onrender.com/api';

function normalizeApiBaseUrl(rawUrl) {
  const cleaned = (rawUrl || '').trim().replace(/\/+$/, '');
  if (!cleaned) return '';
  if (/^https?:\/\//i.test(cleaned)) {
    try {
      const parsed = new URL(cleaned);
      if (!parsed.pathname || parsed.pathname === '/') {
        return `${cleaned}/api`;
      }
    } catch {
      // Keep raw cleaned URL if URL parsing fails
    }
  }
  return cleaned;
}

export function getApiBaseUrl() {
  try {
    const custom = localStorage.getItem(API_URL_STORAGE_KEY);
    if (custom && custom.trim()) {
      const normalizedCustom = normalizeApiBaseUrl(custom);
      if (import.meta.env.PROD && !/^https:\/\//i.test(normalizedCustom)) {
        localStorage.removeItem(API_URL_STORAGE_KEY);
      } else {
        return normalizedCustom;
      }
    }
  } catch {
    // Ignore storage failures
  }
  const configured = import.meta.env.VITE_API_URL || import.meta.env.VITE_API_BASE_URL;
  if (configured && configured.trim()) {
    return normalizeApiBaseUrl(configured);
  }
  return import.meta.env.PROD ? PRODUCTION_RENDER_API_URL : '/api';
}

export function getBackendOriginUrl() {
  const apiBase = getApiBaseUrl();
  if (/^https?:\/\//i.test(apiBase)) {
    return apiBase.replace(/\/api$/i, '');
  }
  return '';
}

export function setApiBaseUrlOverride(nextUrl) {
  const cleaned = normalizeApiBaseUrl(nextUrl);
  try {
    if (cleaned) {
      localStorage.setItem(API_URL_STORAGE_KEY, cleaned);
    } else {
      localStorage.removeItem(API_URL_STORAGE_KEY);
    }
  } catch {
    // Ignore storage failures
  }
  const resolved = getApiBaseUrl();
  api.defaults.baseURL = resolved;
  return resolved;
}

function resolveRequestUrl(config) {
  const base = (config?.baseURL || getApiBaseUrl() || '').replace(/\/+$/, '');
  const path = config?.url || '';
  if (/^https?:\/\//i.test(path)) return path;
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  return `${base}${normalizedPath}`;
}

function safeSerializeResponseData(data) {
  if (data === undefined || data === null) return null;
  if (typeof data === 'string') return data.slice(0, 280);
  try {
    return JSON.stringify(data).slice(0, 280);
  } catch {
    return String(data).slice(0, 280);
  }
}

export function buildApiErrorDiagnostic(error) {
  const config = error?.config || {};
  return {
    requestUrl: resolveRequestUrl(config),
    method: (config.method || 'GET').toUpperCase(),
    status: error?.response?.status ?? null,
    errorResponse: safeSerializeResponseData(error?.response?.data),
    networkError: error?.message || 'Unknown network error',
    code: error?.code || null,
    timeoutMs: config.timeout ?? null,
    origin: typeof window !== 'undefined' ? window.location.origin : null,
    online: typeof navigator !== 'undefined' ? navigator.onLine : true,
  };
}

export function classifyApiError(error) {
  const diagnostic = error?.diagnostic || buildApiErrorDiagnostic(error);
  const status = error?.response?.status;
  const rawBody = typeof error?.response?.data === 'string' ? error.response.data : '';
  const serverMessage =
    typeof error?.response?.data === 'object' && error?.response?.data?.message
      ? String(error.response.data.message)
      : '';
  const isTimeout =
    error?.code === 'ECONNABORTED' ||
    error?.code === 'ETIMEDOUT' ||
    /timeout/i.test(error?.message || '');
  const isOnline = typeof navigator === 'undefined' || navigator.onLine !== false;

  if (!isOnline) {
    return {
      kind: 'offline',
      retryable: false,
      message: 'No internet connection detected. Check your Wi-Fi or mobile data and tap Retry.',
      diagnostic,
    };
  }

  if (status === 403 && /invalid cors/i.test(rawBody || serverMessage)) {
    return {
      kind: 'cors',
      retryable: false,
      message: 'Cross-origin request was blocked by the backend CORS policy for this app origin.',
      diagnostic,
    };
  }

  if (status === 400 || status === 404) {
    return {
      kind: 'invalid_request',
      retryable: false,
      message: serverMessage || `Invalid institution request (HTTP ${status}).`,
      diagnostic,
    };
  }

  if (status === 502 || status === 503 || status === 504) {
    return {
      kind: 'cold_start',
      retryable: true,
      message: `The SMART-ATTEND server is starting up (HTTP ${status}).`,
      diagnostic,
    };
  }

  if (status >= 500) {
    return {
      kind: 'server_error',
      retryable: true,
      message: serverMessage || `SMART-ATTEND server returned an error (HTTP ${status}).`,
      diagnostic,
    };
  }

  if (isTimeout) {
    return {
      kind: 'timeout',
      retryable: true,
      message: 'Connection timed out while waiting for the SMART-ATTEND server.',
      diagnostic,
    };
  }

  if (!error?.response) {
    return {
      kind: 'network',
      retryable: true,
      message: 'Unable to reach the SMART-ATTEND server right now. Check your internet connection or try again shortly.',
      diagnostic,
    };
  }

  return {
    kind: 'unknown',
    retryable: false,
    message: serverMessage || `Unexpected response (HTTP ${status}).`,
    diagnostic,
  };
}

export function getFriendlyErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  const serverMessage =
    typeof error?.response?.data === 'object' && error?.response?.data?.message
      ? String(error.response.data.message).trim()
      : '';
  if (serverMessage) return serverMessage;
  const classified = classifyApiError(error);
  if (classified.kind !== 'unknown' && classified.message) {
    return classified.message;
  }
  return fallback;
}

export function isTransientStartupError(error) {
  return classifyApiError(error).retryable;
}

export async function checkBackendHealth(options = {}) {
  const { timeoutMs = 20000, signal } = options;
  const originRoot = getBackendOriginUrl();
  if (!originRoot) {
    const res = await api.get('/public/auth-config', { timeout: timeoutMs, signal });
    return res.data;
  }
  const res = await api.get(`${originRoot}/actuator/health`, {
    baseURL: '',
    timeout: timeoutMs,
    signal,
  });
  return res.data;
}

function sleepWithAbort(ms, signal) {
  return new Promise((resolve, reject) => {
    if (signal?.aborted) {
      reject(Object.assign(new Error('Request aborted'), { code: 'ERR_CANCELED' }));
      return;
    }
    const timer = setTimeout(() => {
      signal?.removeEventListener('abort', onAbort);
      resolve();
    }, ms);
    const onAbort = () => {
      clearTimeout(timer);
      reject(Object.assign(new Error('Request aborted'), { code: 'ERR_CANCELED' }));
    };
    signal?.addEventListener('abort', onAbort, { once: true });
  });
}

/**
 * Executes an idempotent startup request and, if Render is cold-starting, probes
 * /actuator/health with exponential backoff up to maxWaitMs (default 4 minutes)
 * before retrying the target request once the backend reports UP.
 */
export async function executeWithColdStartRecovery(requestFn, options = {}) {
  const {
    maxWaitMs = 240000,
    requestTimeoutMs = 25000,
    healthTimeoutMs = 20000,
    initialBackoffMs = 3000,
    maxBackoffMs = 30000,
    signal,
    onProgress,
  } = options;

  const startedAt = Date.now();
  let attempt = 0;

  // First try the target endpoint directly so warm requests complete in a single round-trip.
  try {
    attempt += 1;
    onProgress?.({
      phase: 'connecting',
      attempt,
      elapsedMs: 0,
      maxWaitMs,
      nextDelayMs: 0,
      classified: null,
    });
    return await requestFn({ timeout: requestTimeoutMs, signal });
  } catch (initialError) {
    if (signal?.aborted || axios.isCancel(initialError)) {
      throw initialError;
    }
    const classified = classifyApiError(initialError);
    if (!classified.retryable) {
      throw initialError;
    }

    let backoffMs = initialBackoffMs;
    let lastError = initialError;

    while (Date.now() - startedAt < maxWaitMs) {
      const remainingBeforeWait = maxWaitMs - (Date.now() - startedAt);
      const waitMs = Math.min(backoffMs, Math.max(0, remainingBeforeWait));
      if (waitMs <= 0) break;

      onProgress?.({
        phase: 'waiting',
        attempt,
        elapsedMs: Date.now() - startedAt,
        maxWaitMs,
        nextDelayMs: waitMs,
        classified: classifyApiError(lastError),
      });

      await sleepWithAbort(waitMs, signal);
      if (Date.now() - startedAt >= maxWaitMs) break;

      attempt += 1;
      onProgress?.({
        phase: 'probing',
        attempt,
        elapsedMs: Date.now() - startedAt,
        maxWaitMs,
        nextDelayMs: 0,
        classified: classifyApiError(lastError),
      });

      try {
        const probeBudget = Math.min(healthTimeoutMs, Math.max(5000, maxWaitMs - (Date.now() - startedAt)));
        const health = await checkBackendHealth({ timeoutMs: probeBudget, signal });
        const statusText = String(health?.status || '').toUpperCase();
        if (!statusText || statusText === 'UP') {
          onProgress?.({
            phase: 'verifying',
            attempt,
            elapsedMs: Date.now() - startedAt,
            maxWaitMs,
            nextDelayMs: 0,
            classified: null,
          });
          return await requestFn({ timeout: requestTimeoutMs, signal });
        }
        lastError = Object.assign(new Error(`Server health status: ${statusText}`), {
          response: { status: 503, data: health },
          config: { url: '/actuator/health', method: 'get', timeout: probeBudget },
        });
      } catch (probeErr) {
        if (signal?.aborted || axios.isCancel(probeErr)) {
          throw probeErr;
        }
        lastError = probeErr;
        const probeClassified = classifyApiError(probeErr);
        if (!probeClassified.retryable) {
          throw probeErr;
        }
      }

      backoffMs = Math.min(backoffMs * 2, maxBackoffMs);
    }

    throw lastError;
  }
}

export async function requestWithWakeupRetry(requestFn, options = {}) {
  const { maxAttempts = 3, retryDelayMs = 2500, onRetry } = options;
  let lastError;
  for (let attempt = 1; attempt <= maxAttempts; attempt++) {
    try {
      return await requestFn(attempt);
    } catch (error) {
      lastError = error;
      if (attempt < maxAttempts && isTransientStartupError(error)) {
        onRetry?.(attempt, maxAttempts, error);
        await new Promise((resolve) => setTimeout(resolve, retryDelayMs));
        continue;
      }
      throw error;
    }
  }
  throw lastError;
}

const api = axios.create({
  baseURL: getApiBaseUrl(),
  timeout: 25000,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  if (!/^https?:\/\//i.test(config.url || '')) {
    config.baseURL = getApiBaseUrl();
  }
  const token = localStorage.getItem('smartattend_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export const UNAUTHORIZED_EVENT = 'smartattend:unauthorized';

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const diagnostic = buildApiErrorDiagnostic(error);
    error.diagnostic = diagnostic;
    console.error('[SMART-ATTEND API ERROR]', diagnostic);

    if (error.response?.status === 401 && !window.location.pathname.startsWith('/login')) {
      localStorage.removeItem('smartattend_token');
      localStorage.removeItem('smartattend_user');
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT));
      }
    }
    return Promise.reject(error);
  }
);

export const downloadFile = async (url, filename) => {
  const response = await api.get(url, { responseType: 'blob', timeout: 60000 });
  const blobUrl = window.URL.createObjectURL(new Blob([response.data]));
  const link = document.createElement('a');
  link.href = blobUrl;
  link.setAttribute('download', filename);
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(blobUrl);
};

export default api;
