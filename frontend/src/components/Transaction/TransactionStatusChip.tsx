import React from 'react';
import { Chip } from '@mui/material';
import type { TransactionStatus } from '../../types';

interface TransactionStatusChipProps {
  status: TransactionStatus;
  size?: 'small' | 'medium';
}

const statusConfig: Record<
  TransactionStatus,
  { label: string; color: 'success' | 'error' | 'warning' | 'default' | 'secondary'; variant: 'filled' | 'outlined' }
> = {
  COMPLETED:  { label: 'Completed',  color: 'success',   variant: 'filled' },
  FAILED:     { label: 'Failed',     color: 'error',     variant: 'filled' },
  REVERSED:   { label: 'Reversed',   color: 'secondary', variant: 'filled' },
  PENDING:    { label: 'Pending',    color: 'warning',   variant: 'filled' },
  PROCESSING: { label: 'Processing', color: 'warning',   variant: 'filled' },
  INITIATED:  { label: 'Initiated',  color: 'default',   variant: 'outlined' },
};

const TransactionStatusChip: React.FC<TransactionStatusChipProps> = ({ status, size = 'small' }) => {
  const cfg = statusConfig[status] ?? { label: status, color: 'default' as const, variant: 'outlined' as const };
  return (
    <Chip
      label={cfg.label}
      color={cfg.color}
      variant={cfg.variant}
      size={size}
      sx={{ fontWeight: 600, fontSize: size === 'small' ? '0.7rem' : '0.8rem' }}
    />
  );
};

export default TransactionStatusChip;
