import { apiClient } from './apiClient';
import type { AccountDto } from '../types/api';

export const accountService = {
  async getAccounts(): Promise<AccountDto[]> {
    const { data } = await apiClient.get<AccountDto[]>('/accounts');
    return data;
  },

  async getAccount(accountId: number): Promise<AccountDto> {
    const { data } = await apiClient.get<AccountDto>(`/accounts/${accountId}`);
    return data;
  },

  async linkAccount(payload: {
    bankName: string;
    accountHolder: string;
    last4Digits: string;
    initialBalance: number;
    upiPin: string;
  }): Promise<AccountDto> {
    const { data } = await apiClient.post<AccountDto>('/accounts', payload);
    return data;
  },
};
