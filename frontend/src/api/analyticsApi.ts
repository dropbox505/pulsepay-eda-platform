import apiClient from './apiClient';
import type { CustomerJourney, DailyAnalytics, DailyAnalyticsEntry, DashboardSummary } from '../types';

// Raw shape returned by GET /api/v1/analytics/daily/{date} and /range
interface AccountAnalyticsRaw {
  date: string;
  totalAccountsOpened?: number;
  totalKycApproved?: number;
  totalKycRejected?: number;
  totalFraudDetected?: number;
}

function mapEntry(r: AccountAnalyticsRaw): DailyAnalyticsEntry {
  return {
    date: r.date,
    accountsOpened: r.totalAccountsOpened ?? 0,
    kycApproved: r.totalKycApproved ?? 0,
    kycRejected: r.totalKycRejected ?? 0,
    fraudFlagged: r.totalFraudDetected ?? 0,
  };
}

export async function getDashboardSummary(): Promise<DashboardSummary> {
  const response = await apiClient.get<DashboardSummary>('/analytics/dashboard');
  return response.data;
}

// Single-date analytics — backend: GET /api/v1/analytics/daily/{date}
export async function getDailyAnalytics(date: string): Promise<DailyAnalytics> {
  const response = await apiClient.get<AccountAnalyticsRaw>(`/analytics/daily/${date}`);
  return { entries: [mapEntry(response.data)], startDate: date, endDate: date };
}

// Date range analytics — backend: GET /api/v1/analytics/range?from=...&to=...
export async function getAnalyticsRange(from: string, to: string): Promise<DailyAnalytics> {
  const response = await apiClient.get<AccountAnalyticsRaw[]>('/analytics/range', { params: { from, to } });
  return { entries: response.data.map(mapEntry), startDate: from, endDate: to };
}

export async function getCustomerJourney(accountId: string): Promise<CustomerJourney> {
  const response = await apiClient.get<CustomerJourney>(`/analytics/journey/${accountId}`);
  return response.data;
}
