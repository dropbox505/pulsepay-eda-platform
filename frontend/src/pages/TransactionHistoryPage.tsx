import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  FormControl,
  InputLabel,
  MenuItem,
  Pagination,
  Paper,
  Select,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
  Avatar,
} from '@mui/material';
import DownloadIcon from '@mui/icons-material/Download';
import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { getAccountsByCustomer } from '../api/accountApi';
import { getAccountTransactions } from '../api/transactionApi';
import { useAuth } from '../hooks/useAuth';
import MainLayout from '../components/Layout/MainLayout';
import TransactionStatusChip from '../components/Transaction/TransactionStatusChip';
import TransactionTypeIcon from '../components/Transaction/TransactionTypeIcon';
import { downloadTransactionStatement } from '../utils/pdfUtils';
import type { TransactionStatus, TransactionType } from '../types';

function formatCurrency(amount: number, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
}

function formatDate(str: string): string {
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short' }).format(
    new Date(str)
  );
}

const statusFilters: Array<{ label: string; value: TransactionStatus | 'ALL' }> = [
  { label: 'All', value: 'ALL' },
  { label: 'Completed', value: 'COMPLETED' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Failed', value: 'FAILED' },
  { label: 'Reversed', value: 'REVERSED' },
];

const TransactionHistoryPage: React.FC = () => {
  const navigate = useNavigate();
  const { user } = useAuth();

  const [selectedAccountId, setSelectedAccountId] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<TransactionStatus | 'ALL'>('ALL');
  const [typeFilter, setTypeFilter] = useState<TransactionType | 'ALL'>('ALL');
  const [page, setPage] = useState(1);
  const pageSize = 20;

  const { data: accounts } = useQuery({
    queryKey: ['accounts', user?.customerId],
    queryFn: () => getAccountsByCustomer(user!.customerId),
    enabled: Boolean(user?.customerId),
    staleTime: 60_000,
  });

  const accountId = selectedAccountId || accounts?.[0]?.accountId || '';

  const { data: txPage, isLoading, error } = useQuery({
    queryKey: ['transactions', accountId, page - 1, pageSize],
    queryFn: () => getAccountTransactions(accountId, page - 1, pageSize),
    enabled: Boolean(accountId),
    staleTime: 15_000,
  });

  const transactions = txPage?.content ?? [];

  const filteredTx = transactions.filter((tx) => {
    if (statusFilter !== 'ALL' && tx.status !== statusFilter) return false;
    if (typeFilter !== 'ALL' && tx.type !== typeFilter) return false;
    return true;
  });

  const isCredit = (tx: { type: TransactionType; targetAccountId?: string }) =>
    tx.type === 'DEPOSIT' ||
    tx.type === 'INTEREST_CREDIT' ||
    tx.targetAccountId === accountId;

  return (
    <MainLayout>
      <Box>
        {/* Header */}
        <Box
          sx={{
            background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
            borderRadius: 3,
            p: { xs: 2.5, sm: 3 },
            mb: 3,
            color: '#fff',
          }}
        >
          <Box display="flex" justifyContent="space-between" alignItems="center" flexWrap="wrap" gap={2}>
            <Box>
              <Typography variant="h5" fontWeight={700} gutterBottom>
                Transaction History
              </Typography>
              <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.75)' }}>
                {txPage ? `${txPage.totalElements} transactions total` : 'View all your transactions'}
              </Typography>
            </Box>
            <Button
              variant="outlined"
              startIcon={<DownloadIcon />}
              disabled={filteredTx.length === 0}
              sx={{ color: '#fff', borderColor: 'rgba(255,255,255,0.4)', '&:hover': { borderColor: '#fff' }, '&.Mui-disabled': { color: 'rgba(255,255,255,0.4)', borderColor: 'rgba(255,255,255,0.2)' } }}
              onClick={() =>
                downloadTransactionStatement(filteredTx, accounts?.find((a) => a.accountId === accountId)?.accountNumber ?? accountId, { status: statusFilter, type: typeFilter })
              }
            >
              Export PDF
            </Button>
          </Box>
        </Box>

        {/* Filters */}
        <Paper elevation={0} sx={{ p: 2.5, mb: 2.5, borderRadius: 3, border: '1px solid #E8EBF0' }}>
          <Box display="flex" flexWrap="wrap" gap={2} alignItems="center">
            {/* Account selector */}
            <FormControl size="small" sx={{ minWidth: 220 }}>
              <InputLabel>Account</InputLabel>
              <Select
                label="Account"
                value={selectedAccountId || accounts?.[0]?.accountId || ''}
                onChange={(e) => { setSelectedAccountId(e.target.value); setPage(1); }}
              >
                {(accounts ?? []).map((acc) => (
                  <MenuItem key={acc.accountId} value={acc.accountId}>
                    {acc.accountNumber} ({acc.accountType})
                  </MenuItem>
                ))}
              </Select>
            </FormControl>

            {/* Type filter */}
            <FormControl size="small" sx={{ minWidth: 160 }}>
              <InputLabel>Type</InputLabel>
              <Select
                label="Type"
                value={typeFilter}
                onChange={(e) => { setTypeFilter(e.target.value as TransactionType | 'ALL'); setPage(1); }}
              >
                <MenuItem value="ALL">All Types</MenuItem>
                {(['DEPOSIT','WITHDRAWAL','TRANSFER','BILL_PAYMENT','LOAN_PAYMENT','INTEREST_CREDIT'] as TransactionType[]).map((t) => (
                  <MenuItem key={t} value={t}>{t.replace('_', ' ')}</MenuItem>
                ))}
              </Select>
            </FormControl>

            {/* Status chips */}
            <Box display="flex" gap={1} flexWrap="wrap">
              {statusFilters.map((f) => (
                <Chip
                  key={f.value}
                  label={f.label}
                  onClick={() => { setStatusFilter(f.value); setPage(1); }}
                  variant={statusFilter === f.value ? 'filled' : 'outlined'}
                  color={statusFilter === f.value ? 'primary' : 'default'}
                  size="small"
                  sx={{ cursor: 'pointer' }}
                />
              ))}
            </Box>
          </Box>
        </Paper>

        {/* Table */}
        <Paper elevation={0} sx={{ borderRadius: 3, border: '1px solid #E8EBF0', overflow: 'hidden' }}>
          <TableContainer>
            <Table>
              <TableHead>
                <TableRow sx={{ bgcolor: '#F8FAFC' }}>
                  <TableCell sx={{ fontWeight: 600, color: 'text.secondary', fontSize: '0.78rem', textTransform: 'uppercase' }}>Date</TableCell>
                  <TableCell sx={{ fontWeight: 600, color: 'text.secondary', fontSize: '0.78rem', textTransform: 'uppercase' }}>Reference</TableCell>
                  <TableCell sx={{ fontWeight: 600, color: 'text.secondary', fontSize: '0.78rem', textTransform: 'uppercase' }}>Type</TableCell>
                  <TableCell sx={{ fontWeight: 600, color: 'text.secondary', fontSize: '0.78rem', textTransform: 'uppercase' }}>Description</TableCell>
                  <TableCell align="right" sx={{ fontWeight: 600, color: 'text.secondary', fontSize: '0.78rem', textTransform: 'uppercase' }}>Amount</TableCell>
                  <TableCell sx={{ fontWeight: 600, color: 'text.secondary', fontSize: '0.78rem', textTransform: 'uppercase' }}>Status</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {isLoading &&
                  Array.from({ length: 8 }).map((_, i) => (
                    <TableRow key={i}>
                      {Array.from({ length: 6 }).map((__, j) => (
                        <TableCell key={j}><Skeleton variant="text" /></TableCell>
                      ))}
                    </TableRow>
                  ))}

                {error && (
                  <TableRow>
                    <TableCell colSpan={6}>
                      <Alert severity="error">Failed to load transactions. Please try again.</Alert>
                    </TableCell>
                  </TableRow>
                )}

                {!isLoading && !error && filteredTx.length === 0 && (
                  <TableRow>
                    <TableCell colSpan={6}>
                      <Box textAlign="center" py={6}>
                        <ReceiptLongIcon sx={{ fontSize: 48, color: '#B0BEC5', mb: 1 }} />
                        <Typography variant="body1" color="text.secondary">No transactions found</Typography>
                        <Button
                          variant="contained"
                          size="small"
                          sx={{ mt: 2 }}
                          onClick={() => navigate('/transactions/new')}
                        >
                          Make a Transaction
                        </Button>
                      </Box>
                    </TableCell>
                  </TableRow>
                )}

                {filteredTx.map((tx) => {
                  const credit = isCredit(tx);
                  return (
                    <TableRow
                      key={tx.id}
                      hover
                      sx={{ cursor: 'pointer' }}
                      onClick={() => navigate(`/transactions/${tx.id}`)}
                    >
                      <TableCell>
                        <Typography variant="body2" color="text.secondary" sx={{ whiteSpace: 'nowrap' }}>
                          {formatDate(tx.createdAt)}
                        </Typography>
                      </TableCell>
                      <TableCell>
                        <Tooltip title={tx.referenceNumber}>
                          <Typography variant="body2" sx={{ fontFamily: 'monospace', fontSize: '0.78rem', color: '#1A237E' }}>
                            {tx.referenceNumber.slice(0, 16)}…
                          </Typography>
                        </Tooltip>
                      </TableCell>
                      <TableCell>
                        <Box display="flex" alignItems="center" gap={1}>
                          <TransactionTypeIcon type={tx.type} />
                          <Typography variant="body2">{tx.type.replace(/_/g, ' ')}</Typography>
                        </Box>
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2" color="text.secondary" sx={{ maxWidth: 200, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                          {tx.description || '—'}
                        </Typography>
                      </TableCell>
                      <TableCell align="right">
                        <Typography
                          variant="body2"
                          fontWeight={600}
                          sx={{ color: credit ? '#2E7D32' : '#C62828' }}
                        >
                          {credit ? '+' : '-'}{formatCurrency(tx.amount, tx.currency)}
                        </Typography>
                      </TableCell>
                      <TableCell>
                        <TransactionStatusChip status={tx.status} />
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </TableContainer>

          {txPage && txPage.totalPages > 1 && (
            <Box display="flex" justifyContent="center" py={2}>
              <Pagination
                count={txPage.totalPages}
                page={page}
                onChange={(_, v) => setPage(v)}
                color="primary"
                shape="rounded"
              />
            </Box>
          )}
        </Paper>
      </Box>
    </MainLayout>
  );
};

export default TransactionHistoryPage;
