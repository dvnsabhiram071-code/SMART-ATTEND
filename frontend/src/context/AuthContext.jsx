import React, { createContext, useContext, useState, useEffect } from 'react';
import api, { UNAUTHORIZED_EVENT, executeWithColdStartRecovery } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      const raw = localStorage.getItem('smartattend_user');
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState(Boolean(localStorage.getItem('smartattend_token')));

  useEffect(() => {
    const handleUnauthorized = () => setUser(null);
    window.addEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);
  }, []);

  useEffect(() => {
    const token = localStorage.getItem('smartattend_token');
    if (!token) {
      setLoading(false);
      return undefined;
    }

    let active = true;
    const controller = new AbortController();

    executeWithColdStartRecovery(
      ({ timeout, signal }) => api.get('/auth/me', { timeout, signal }),
      {
        maxWaitMs: 60000,
        requestTimeoutMs: 15000,
        healthTimeoutMs: 12000,
        initialBackoffMs: 2500,
        maxBackoffMs: 12000,
        signal: controller.signal,
      }
    )
      .then((res) => {
        if (!active) return;
        setUser(res.data);
        try {
          localStorage.setItem('smartattend_user', JSON.stringify(res.data));
        } catch {
          // Ignore storage errors
        }
      })
      .catch((err) => {
        if (!active || controller.signal.aborted || err?.code === 'ERR_CANCELED') return;
        const status = err?.response?.status;
        if (status === 401 || status === 403) {
          localStorage.removeItem('smartattend_token');
          localStorage.removeItem('smartattend_user');
          setUser(null);
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, []);

  const persistSession = (token, loggedUser) => {
    localStorage.setItem('smartattend_token', token);
    localStorage.setItem('smartattend_user', JSON.stringify(loggedUser));
    setUser(loggedUser);
    return loggedUser;
  };

  const login = async (identifier, password, captchaToken, institutionSubdomain) => {
    const res = await api.post('/auth/login', {
      identifier,
      password,
      captchaToken,
      institutionSubdomain,
    });
    const { token, requiresPasswordChange, user: loggedUser } = res.data;
    persistSession(token, { ...loggedUser, mustChangePassword: Boolean(requiresPasswordChange || loggedUser.mustChangePassword) });
    return {
      requiresPasswordChange: Boolean(requiresPasswordChange || loggedUser.mustChangePassword),
      user: loggedUser,
    };
  };

  const completeFirstLoginPasswordChange = async (temporaryPassword, newPassword, confirmPassword) => {
    const res = await api.post('/auth/first-login/change-password', {
      temporaryPassword,
      newPassword,
      confirmPassword,
    });
    const { token, user: updatedUser } = res.data;
    return persistSession(token, updatedUser);
  };

  const logout = () => {
    localStorage.removeItem('smartattend_token');
    localStorage.removeItem('smartattend_user');
    setUser(null);
  };

  const refreshUser = async () => {
    const res = await api.get('/auth/me');
    setUser(res.data);
    localStorage.setItem('smartattend_user', JSON.stringify(res.data));
    return res.data;
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        login,
        completeFirstLoginPasswordChange,
        logout,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
