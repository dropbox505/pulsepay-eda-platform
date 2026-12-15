import apiClient from './apiClient';
import type { AuditEvent, AuditTrailResponse } from '../types';

interface AuditLogRaw {
  id: string;
  auditId: string;
  eventType: string;
  aggregateId: string;
  action: string;
  actorId: string;
  ipAddress: string;
  checksum: string;
  integrityValid: boolean;
  eventTimestamp: string;
  newValue?: string;
  oldValue?: string;
}

interface AuditPageRaw {
  content: AuditLogRaw[];
  totalElements: number;
}

function mapAuditEvent(r: AuditLogRaw): AuditEvent {
  return {
    auditId: r.auditId,
    eventId: r.id ?? r.auditId,
    eventType: r.eventType,
    aggregateId: r.aggregateId,
    action: r.action,
    actor: r.actorId,
    timestamp: r.eventTimestamp,
    details: r.newValue ?? r.oldValue ?? '',
    ipAddress: r.ipAddress,
    checksum: r.checksum,
    integrityValid: r.integrityValid,
  };
}

export async function getAuditTrail(accountId: string, page = 0, size = 20): Promise<AuditTrailResponse> {
  const response = await apiClient.get<AuditPageRaw>(`/audit/${accountId}`, { params: { page, size } });
  return {
    accountId,
    totalEvents: response.data.totalElements,
    integrityVerified: response.data.content.every((e) => e.integrityValid),
    events: response.data.content.map(mapAuditEvent),
  };
}

// auditId is from AuditEvent.auditId
export async function verifyAuditIntegrity(auditId: string): Promise<{ valid: boolean; message: string }> {
  const response = await apiClient.get<{ valid: boolean; message: string }>(
    `/audit/verify/${auditId}`
  );
  return response.data;
}
