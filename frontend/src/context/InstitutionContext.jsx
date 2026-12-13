import React, { createContext, useCallback, useContext, useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { buildInstitutionUrl } from '../utils/institutionUrl';

export { buildInstitutionUrl };

const SUBDOMAIN_KEY = 'smartattend_institution_subdomain';
const URL_KEY = 'smartattend_institution_url';

const InstitutionContext = createContext(null);

export function InstitutionProvider({ children }) {
  const [subdomain, setSubdomain] = useState(() => {
    try {
      const saved = localStorage.getItem(SUBDOMAIN_KEY);
      if (saved) return saved;
      return Capacitor.isNativePlatform() ? 'kishkindauniversity' : '';
    } catch {
      return '';
    }
  });

  const [institutionUrl, setInstitutionUrl] = useState(() => {
    try {
      const savedUrl = localStorage.getItem(URL_KEY);
      if (savedUrl) return savedUrl;
      const savedSub = localStorage.getItem(SUBDOMAIN_KEY)
        || (Capacitor.isNativePlatform() ? 'kishkindauniversity' : '');
      return buildInstitutionUrl(savedSub);
    } catch {
      return '';
    }
  });

  const saveInstitution = useCallback((nextSubdomain) => {
    const normalized = (nextSubdomain || '').trim().toLowerCase();
    const url = buildInstitutionUrl(normalized);
    setSubdomain(normalized);
    setInstitutionUrl(url);
    try {
      if (normalized) {
        localStorage.setItem(SUBDOMAIN_KEY, normalized);
        localStorage.setItem(URL_KEY, url);
      } else {
        localStorage.removeItem(SUBDOMAIN_KEY);
        localStorage.removeItem(URL_KEY);
      }
    } catch {
      // Ignore storage quota or private mode failures
    }
    return { subdomain: normalized, institutionUrl: url };
  }, []);

  const clearInstitution = useCallback(() => {
    saveInstitution('');
  }, [saveInstitution]);

  return (
    <InstitutionContext.Provider
      value={{ subdomain, institutionUrl, saveInstitution, clearInstitution }}
    >
      {children}
    </InstitutionContext.Provider>
  );
}

export function useInstitution() {
  return useContext(InstitutionContext);
}
