import axios from 'axios';
import { apiClient } from './apiClient';
import type { PaymentResultDto } from '../types/api';

export interface ProcessPaymentPayload {
  accountId: number;
  amount: number;
  biometricTemplate: string;
  upiPin: string;
}

export const paymentService = {
  /**
   * Sends the payment request with a unique Idempotency-Key header.
   * Note: HTTP 422 responses from the backend represent declined business payments
   * (e.g., INVALID_UPI_PIN, INSUFFICIENT_BALANCE, INVALID_BIOMETRIC) and return a
   * structured PaymentResultDto rather than throwing a generic network error.
   */
  async processPayment(
    payload: ProcessPaymentPayload,
    idempotencyKey: string
  ): Promise<{ result: PaymentResultDto; isReplay: boolean }> {
    try {
      const response = await apiClient.post<PaymentResultDto>('/payments', payload, {
        headers: {
          'Idempotency-Key': idempotencyKey,
        },
        validateStatus: (status) => status === 200 || status === 422,
      });
      return {
        result: response.data,
        isReplay: response.headers['x-idempotency-replay'] === 'true',
      };
    } catch (err) {
      if (axios.isAxiosError(err) && err.response?.data) {
        throw err;
      }
      throw err;
    }
  },
};
