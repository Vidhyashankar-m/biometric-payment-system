import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import {
  clearSessionToken,
  getSessionToken,
  registerUnauthorizedHandler,
} from '../services/apiClient';
import { authService } from '../services/authService';
import type { UserDto } from '../types/api';

interface AuthContextValue {
  user: UserDto | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  setAuthenticatedUser: (user: UserDto) => void;
  refreshProfile: () => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserDto | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const handleForcedLogout = useCallback(() => {
    clearSessionToken();
    setUser(null);
  }, []);

  const refreshProfile = useCallback(async () => {
    const token = getSessionToken();
    if (!token) {
      setUser(null);
      setIsLoading(false);
      return;
    }
    try {
      const profile = await authService.getProfile();
      setUser(profile.user);
    } catch {
      clearSessionToken();
      setUser(null);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    registerUnauthorizedHandler(handleForcedLogout);
    void refreshProfile();
    return () => registerUnauthorizedHandler(null);
  }, [handleForcedLogout, refreshProfile]);

  const setAuthenticatedUser = useCallback((nextUser: UserDto) => {
    setUser(nextUser);
    setIsLoading(false);
  }, []);

  const logout = useCallback(async () => {
    try {
      await authService.logout();
    } catch {
      clearSessionToken();
    } finally {
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: user !== null,
        isLoading,
        setAuthenticatedUser,
        refreshProfile,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider.');
  }
  return ctx;
}
