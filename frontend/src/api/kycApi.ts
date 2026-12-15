import apiClient from './apiClient';
import type { KycStatus, KycStatusResponse } from '../types';

interface BackendKycStatus {
  kycId: string;
  accountId: string;
  customerId: string;
  kycStatus: string;
  riskScore: number;
  rejectionReason?: string;
  createdAt: string;
  updatedAt: string;
}

function deriveRiskLevel(score: number): 'LOW' | 'MEDIUM' | 'HIGH' {
  if (score < 30) return 'LOW';
  if (score < 60) return 'MEDIUM';
  return 'HIGH';
}

function mapKycStatus(r: BackendKycStatus): KycStatusResponse {
  return {
    kycId: r.kycId,
    accountId: r.accountId,
    status: r.kycStatus as KycStatus,
    riskScore: r.riskScore ?? 0,
    riskLevel: deriveRiskLevel(r.riskScore ?? 0),
    verificationSteps: [],
    submittedAt: r.createdAt,
    updatedAt: r.updatedAt,
    rejectionReason: r.rejectionReason,
  };
}

export async function getKycStatus(accountId: string): Promise<KycStatusResponse> {
  const response = await apiClient.get<BackendKycStatus>(`/kyc/status/${accountId}`);
  return mapKycStatus(response.data);
}

// kycId is returned by getKycStatus as response.kycId
export async function submitKycDocuments(
  kycId: string,
  documentType: string,
  documentUrl: string
): Promise<KycStatusResponse> {
  const response = await apiClient.post<BackendKycStatus>(
    `/kyc/${kycId}/documents`,
    { documentType, documentUrl }
  );
  return mapKycStatus(response.data);
}
