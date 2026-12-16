import apiClient from './apiClient';
import type { AccountResponse, AccountType, AccountStatus, BalanceResponse, OpenAccountRequest } from '../types';

interface BackendAccountResponse {
  accountId: string;
  accountNumber: string;
  customerId: string;
  customerName: string;
  customerEmail: string;
  accountType: AccountType;
  accountStatus: AccountStatus;
  balance: number;
  currency: string;
  interestRate?: number;
  overdraftLimit?: number;
  createdAt: string;
  updatedAt: string;
}

function mapAccount(r: BackendAccountResponse): AccountResponse {
  const [firstName = '', ...rest] = (r.customerName ?? '').split(' ');
  return {
    accountId: r.accountId,
    accountNumber: r.accountNumber,
    accountType: r.accountType,
    accountStatus: r.accountStatus,
    balance: r.balance,
    currency: r.currency,
    createdAt: r.createdAt,
    updatedAt: r.updatedAt,
    customer: {
      customerId: r.customerId,
      firstName,
      lastName: rest.join(' '),
      email: r.customerEmail,
      phone: '',
    },
  };
}

export async function openAccount(data: OpenAccountRequest): Promise<AccountResponse> {
  const response = await apiClient.post<BackendAccountResponse>('/accounts', data);
  return mapAccount(response.data);
}

export async function getAccount(accountId: string): Promise<AccountResponse> {
  const response = await apiClient.get<BackendAccountResponse>(`/accounts/${accountId}`);
  return mapAccount(response.data);
}

export async function getAccountsByCustomer(customerId: string): Promise<AccountResponse[]> {
  const response = await apiClient.get<BackendAccountResponse[]>(`/accounts/customer/${customerId}`);
  return response.data.map(mapAccount);
}

export async function getAccountBalance(accountId: string): Promise<BalanceResponse> {
  const response = await apiClient.get<BalanceResponse>(`/accounts/${accountId}/balance`);
  return response.data;
}

export async function suspendAccount(accountId: string): Promise<AccountResponse> {
  const response = await apiClient.put<BackendAccountResponse>(
    `/accounts/${accountId}/status`,
    null,
    { params: { status: 'SUSPENDED' } }
  );
  return mapAccount(response.data);
}

export async function closeAccount(accountId: string): Promise<AccountResponse> {
  const response = await apiClient.put<BackendAccountResponse>(
    `/accounts/${accountId}/status`,
    null,
    { params: { status: 'CLOSED' } }
  );
  return mapAccount(response.data);
}

export async function activateAccount(accountId: string): Promise<AccountResponse> {
  const response = await apiClient.put<BackendAccountResponse>(
    `/accounts/${accountId}/status`,
    null,
    { params: { status: 'ACTIVE' } }
  );
  return mapAccount(response.data);
}

export async function updateAccountStatus(
  accountId: string,
  status: 'ACTIVE' | 'SUSPENDED' | 'CLOSED'
): Promise<AccountResponse> {
  const response = await apiClient.put<BackendAccountResponse>(
    `/accounts/${accountId}/status`,
    null,
    { params: { status } }
  );
  return mapAccount(response.data);
}
