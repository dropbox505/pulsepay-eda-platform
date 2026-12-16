import apiClient from './apiClient';
import type {
  TransactionRequest,
  TransactionResponse,
  PageResponse,
  ApiResponse,
  BulkTransferRequest,
} from '../types';

export const initiateTransaction = async (
  request: TransactionRequest
): Promise<TransactionResponse> => {
  const payload = {
    ...request,
    idempotencyKey: request.idempotencyKey || crypto.randomUUID(),
  };
  const { data } = await apiClient.post<ApiResponse<TransactionResponse>>(
    '/transactions',
    payload
  );
  return data.data;
};

export const processBulkTransfer = async (
  request: BulkTransferRequest
): Promise<TransactionResponse[]> => {
  const payload = {
    ...request,
    idempotencyKey: request.idempotencyKey || crypto.randomUUID(),
  };
  const { data } = await apiClient.post<ApiResponse<TransactionResponse[]>>(
    '/transactions/bulk',
    payload
  );
  return data.data;
};

export const getTransaction = async (id: string): Promise<TransactionResponse> => {
  const { data } = await apiClient.get<ApiResponse<TransactionResponse>>(
    `/transactions/${id}`
  );
  return data.data;
};

export const getAccountTransactions = async (
  accountId: string,
  page = 0,
  size = 20
): Promise<PageResponse<TransactionResponse>> => {
  const { data } = await apiClient.get<ApiResponse<PageResponse<TransactionResponse>>>(
    `/transactions/account/${accountId}`,
    { params: { page, size, sortBy: 'createdAt' } }
  );
  return data.data;
};

export const reverseTransaction = async (
  id: string,
  reason: string
): Promise<TransactionResponse> => {
  const { data } = await apiClient.post<ApiResponse<TransactionResponse>>(
    `/transactions/${id}/reverse`,
    null,
    { params: { reason } }
  );
  return data.data;
};
