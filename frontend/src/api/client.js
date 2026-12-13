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
    if (custom && custom.trim()) return normalizeApiBaseUrl(custom);
  } catch {
    // Ignore storage failures
  }
  const configured = import.meta.env.VITE_API_URL || import.meta.env.VITE_API_BASE_URL;
  if (configured && configured.trim()) {
    return normalizeApiBaseUrl(configured);
  }
  return import.meta.env.PROD ? PRODUCTION_RENDER_API_URL : '/api';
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

const api = axios.create({
  baseURL: getApiBaseUrl(),
  timeout: 45000,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  config.baseURL = getApiBaseUrl();
  const token = localStorage.getItem('smartattend_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 && !window.location.pathname.startsWith('/login')) {
      localStorage.removeItem('smartattend_token');
      localStorage.removeItem('smartattend_user');
    }
    return Promise.reject(error);
  }
);

export const downloadFile = async (url, filename) => {
  const response = await api.get(url, { responseType: 'blob' });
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
