import { apiClient } from './apiClient';
import type { TransactionDto } from '../types/api';

export const transactionService = {
  async getTransactions(): Promise<TransactionDto[]> {
    const { data } = await apiClient.get<TransactionDto[]>('/transactions');
    return data;
  },
};
