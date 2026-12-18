import { apiClient, clearSessionToken, setSessionToken } from './apiClient';
import type { AuthResponse, HealthResponse, ProfileResponse } from '../types/api';

export const authService = {
  async checkHealth(): Promise<HealthResponse> {
    const { data } = await apiClient.get<HealthResponse>('/health');
    return data;
  },

  async register(payload: {
    name: string;
    email: string;
    biometricTemplate: string;
  }): Promise<AuthResponse> {
    const { data } = await apiClient.post<AuthResponse>('/auth/register', payload);
    setSessionToken(data.token);
    return data;
  },

  async login(payload: {
    identifier: string;
    biometricTemplate: string;
  }): Promise<AuthResponse> {
    const { data } = await apiClient.post<AuthResponse>('/auth/login', payload);
    setSessionToken(data.token);
    return data;
  },

  async logout(): Promise<void> {
    try {
      await apiClient.post('/auth/logout');
    } finally {
      clearSessionToken();
    }
  },

  async getProfile(): Promise<ProfileResponse> {
    const { data } = await apiClient.get<ProfileResponse>('/profile');
    return data;
  },
};
