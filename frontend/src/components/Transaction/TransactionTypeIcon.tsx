import React from 'react';
import SwapHorizIcon from '@mui/icons-material/SwapHoriz';
import AddCircleIcon from '@mui/icons-material/AddCircle';
import RemoveCircleIcon from '@mui/icons-material/RemoveCircle';
import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import TrendingUpIcon from '@mui/icons-material/TrendingUp';
import type { TransactionType } from '../../types';

interface TransactionTypeIconProps {
  type: TransactionType;
  fontSize?: 'small' | 'medium' | 'large';
}

const typeConfig: Record<TransactionType, { icon: React.ReactNode; color: string }> = {
  TRANSFER:        { icon: <SwapHorizIcon />,    color: '#1565C0' },
  DEPOSIT:         { icon: <AddCircleIcon />,    color: '#2E7D32' },
  WITHDRAWAL:      { icon: <RemoveCircleIcon />, color: '#C62828' },
  BILL_PAYMENT:    { icon: <ReceiptLongIcon />,  color: '#0277BD' },
  LOAN_PAYMENT:    { icon: <AccountBalanceIcon />, color: '#6A1B9A' },
  INTEREST_CREDIT: { icon: <TrendingUpIcon />,  color: '#2E7D32' },
};

const TransactionTypeIcon: React.FC<TransactionTypeIconProps> = ({ type }) => {
  const cfg = typeConfig[type] ?? typeConfig.TRANSFER;
  return (
    <span style={{ color: cfg.color, display: 'flex', alignItems: 'center' }}>
      {cfg.icon}
    </span>
  );
};

export { typeConfig };
export default TransactionTypeIcon;
