import { apiClient } from './apiClient';
import type { DashboardSummaryDto } from '../types/api';

export const dashboardService = {
  async getSummary(): Promise<DashboardSummaryDto> {
    const { data } = await apiClient.get<DashboardSummaryDto>('/dashboard/summary');
    return data;
  },
};
