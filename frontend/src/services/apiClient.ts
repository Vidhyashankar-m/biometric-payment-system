import axios, { AxiosError } from 'axios';
import type { ApiError } from '../types/api';

const SESSION_TOKEN_KEY = 'biopay_session_token';

export function getSessionToken(): string | null {
  try {
    return sessionStorage.getItem(SESSION_TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setSessionToken(token: string): void {
  try {
    sessionStorage.setItem(SESSION_TOKEN_KEY, token);
  } catch {
    // Ignore storage unavailability
  }
}

export function clearSessionToken(): void {
  try {
    sessionStorage.removeItem(SESSION_TOKEN_KEY);
  } catch {
    // Ignore storage unavailability
  }
}

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const token = getSessionToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

type UnauthorizedHandler = () => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

export function registerUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<{ error?: string; code?: string }>) => {
    const status = error.response?.status ?? 0;
    const isAuthAttempt =
      error.config?.url?.includes('/auth/login') ||
      error.config?.url?.includes('/auth/register');

    if (status === 401 && !isAuthAttempt) {
      clearSessionToken();
      unauthorizedHandler?.();
    }

    const normalized: ApiError = {
      status,
      code: error.response?.data?.code ?? (status === 0 ? 'NETWORK_ERROR' : 'API_ERROR'),
      message:
        error.response?.data?.error ??
        (status === 0
          ? 'Cannot reach the Java backend API. Ensure ApiServer is running on 127.0.0.1:8080.'
          : 'An unexpected error occurred. Please try again.'),
    };
    return Promise.reject(normalized);
  }
);

export function toApiError(err: unknown): ApiError {
  if (typeof err === 'object' && err !== null && 'message' in err && 'code' in err) {
    return err as ApiError;
  }
  return {
    status: 0,
    code: 'UNKNOWN_ERROR',
    message: 'An unexpected error occurred. Please try again.',
  };
}
