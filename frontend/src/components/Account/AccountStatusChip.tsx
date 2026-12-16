import React from 'react';
import { Chip } from '@mui/material';
import type { AccountStatus } from '../../types';

interface AccountStatusChipProps {
  status: AccountStatus | string;
  size?: 'small' | 'medium';
}

function getStatusConfig(status: string): { label: string; color: 'default' | 'primary' | 'secondary' | 'error' | 'info' | 'success' | 'warning'; variant: 'filled' | 'outlined' } {
  switch (status?.toUpperCase()) {
    case 'ACTIVE':
    case 'KYC_APPROVED':
      return { label: status === 'ACTIVE' ? 'Active' : 'KYC Approved', color: 'success', variant: 'filled' };
    case 'PENDING':
    case 'KYC_PENDING':
    case 'PENDING_KYC':
      return { label: 'Pending', color: 'warning', variant: 'filled' };
    case 'KYC_IN_PROGRESS':
      return { label: 'KYC In Progress', color: 'info', variant: 'filled' };
    case 'SUSPENDED':
      return { label: 'Suspended', color: 'error', variant: 'filled' };
    case 'CLOSED':
      return { label: 'Closed', color: 'default', variant: 'outlined' };
    case 'KYC_REJECTED':
      return { label: 'KYC Rejected', color: 'error', variant: 'filled' };
    default:
      return { label: status, color: 'default', variant: 'outlined' };
  }
}

const AccountStatusChip: React.FC<AccountStatusChipProps> = ({ status, size = 'small' }) => {
  const config = getStatusConfig(status);
  return (
    <Chip
      label={config.label}
      color={config.color}
      variant={config.variant}
      size={size}
      sx={{ fontWeight: 600 }}
    />
  );
};

export default AccountStatusChip;
