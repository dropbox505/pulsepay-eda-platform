import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  Divider,
  Grid,
  Paper,
  Skeleton,
  Step,
  StepLabel,
  Stepper,
  TextField,
  Typography,
} from '@mui/material';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import DownloadIcon from '@mui/icons-material/Download';
import UndoIcon from '@mui/icons-material/Undo';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { getTransaction, reverseTransaction } from '../api/transactionApi';
import MainLayout from '../components/Layout/MainLayout';
import TransactionStatusChip from '../components/Transaction/TransactionStatusChip';
import TransactionTypeIcon from '../components/Transaction/TransactionTypeIcon';
import { downloadTransactionReceipt } from '../utils/pdfUtils';

function formatCurrency(amount: number, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
}

function formatDate(str?: string): string {
  if (!str) return '—';
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'long', timeStyle: 'medium' }).format(
    new Date(str)
  );
}

const statusSteps = ['INITIATED', 'PROCESSING', 'COMPLETED'];

const TransactionDetailPage: React.FC = () => {
  const { transactionId } = useParams<{ transactionId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [reverseOpen, setReverseOpen] = useState(false);
  const [reverseReason, setReverseReason] = useState('');

  const { data: tx, isLoading, error } = useQuery({
    queryKey: ['transaction', transactionId],
    queryFn: () => getTransaction(transactionId!),
    enabled: Boolean(transactionId),
    staleTime: 15_000,
  });

  const reverseMutation = useMutation({
    mutationFn: () => reverseTransaction(transactionId!, reverseReason),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['transaction', transactionId] });
      queryClient.invalidateQueries({ queryKey: ['transactions'] });
      setReverseOpen(false);
    },
  });

  const isCredit =
    tx &&
    (tx.type === 'DEPOSIT' || tx.type === 'INTEREST_CREDIT');

  const activeStep =
    tx?.status === 'FAILED' || tx?.status === 'REVERSED'
      ? 2
      : tx?.status === 'COMPLETED'
      ? 2
      : tx?.status === 'PROCESSING'
      ? 1
      : 0;

  const stepError = tx?.status === 'FAILED';

  return (
    <MainLayout>
      <Box maxWidth={800} mx="auto">
        {/* Back button */}
        <Button
          startIcon={<ArrowBackIcon />}
          onClick={() => navigate('/transactions')}
          sx={{ mb: 2, color: 'text.secondary' }}
        >
          Back to Transactions
        </Button>

        {isLoading && (
          <Box>
            <Skeleton variant="rounded" height={120} sx={{ mb: 2, borderRadius: 3 }} />
            <Skeleton variant="rounded" height={300} sx={{ borderRadius: 3 }} />
          </Box>
        )}

        {error && (
          <Alert severity="error" sx={{ borderRadius: 2 }}>
            Failed to load transaction. Please go back and try again.
          </Alert>
        )}

        {tx && (
          <>
            {/* Header card */}
            <Box
              sx={{
                background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
                borderRadius: 3,
                p: { xs: 2.5, sm: 3 },
                mb: 3,
                color: '#fff',
              }}
            >
              <Box display="flex" justifyContent="space-between" alignItems="flex-start" flexWrap="wrap" gap={2}>
                <Box>
                  <Box display="flex" alignItems="center" gap={1} mb={1}>
                    <Box sx={{ '& svg': { fontSize: 22, color: 'rgba(255,255,255,0.9)' } }}>
                      <TransactionTypeIcon type={tx.type} />
                    </Box>
                    <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.8)' }}>
                      {tx.type.replace(/_/g, ' ')}
                    </Typography>
                  </Box>
                  <Typography variant="h4" fontWeight={700} sx={{ mb: 0.5 }}>
                    <span style={{ color: isCredit ? '#A5D6A7' : '#EF9A9A' }}>
                      {isCredit ? '+' : '-'}
                    </span>
                    {formatCurrency(tx.amount, tx.currency)}
                  </Typography>
                  <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.65)', fontFamily: 'monospace' }}>
                    {tx.referenceNumber}
                  </Typography>
                </Box>
                <Box textAlign="right">
                  <TransactionStatusChip status={tx.status} size="medium" />
                  <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.65)', display: 'block', mt: 1 }}>
                    {formatDate(tx.initiatedAt)}
                  </Typography>
                </Box>
              </Box>
            </Box>

            {/* Status timeline */}
            <Paper elevation={0} sx={{ p: 3, mb: 3, borderRadius: 3, border: '1px solid #E8EBF0' }}>
              <Typography variant="subtitle1" fontWeight={600} gutterBottom>
                Transaction Status
              </Typography>
              <Stepper activeStep={activeStep} alternativeLabel sx={{ mt: 2 }}>
                {statusSteps.map((label, idx) => {
                  const isErrorStep = stepError && idx === 2;
                  return (
                    <Step key={label} completed={!stepError && idx <= activeStep}>
                      <StepLabel
                        error={isErrorStep}
                        optional={
                          idx === 2 && tx.completedAt ? (
                            <Typography variant="caption">{formatDate(tx.completedAt)}</Typography>
                          ) : idx === 0 ? (
                            <Typography variant="caption">{formatDate(tx.initiatedAt)}</Typography>
                          ) : undefined
                        }
                      >
                        {isErrorStep ? 'Failed' : tx.status === 'REVERSED' && idx === 2 ? 'Reversed' : label}
                      </StepLabel>
                    </Step>
                  );
                })}
              </Stepper>
              {tx.failureReason && (
                <Alert severity="error" sx={{ mt: 2, borderRadius: 2 }}>
                  {tx.failureReason}
                </Alert>
              )}
            </Paper>

            {/* Details grid */}
            <Paper elevation={0} sx={{ p: 3, mb: 3, borderRadius: 3, border: '1px solid #E8EBF0' }}>
              <Typography variant="subtitle1" fontWeight={600} gutterBottom>
                Transaction Details
              </Typography>
              <Divider sx={{ mb: 2 }} />
              <Grid container spacing={2}>
                {[
                  { label: 'Transaction ID', value: tx.id },
                  { label: 'Reference Number', value: tx.referenceNumber },
                  { label: 'Type', value: tx.type.replace(/_/g, ' ') },
                  { label: 'Channel', value: tx.channel ?? '—' },
                  { label: 'Source Account', value: tx.sourceAccountNumber },
                  { label: 'Target Account', value: tx.targetAccountNumber ?? '—' },
                  { label: 'Currency', value: tx.currency },
                  { label: 'Fee Amount', value: tx.feeAmount ? formatCurrency(tx.feeAmount, tx.currency) : '—' },
                  { label: 'Initiated At', value: formatDate(tx.initiatedAt) },
                  { label: 'Completed At', value: formatDate(tx.completedAt) },
                  { label: 'Correlation ID', value: tx.correlationId ?? '—' },
                  { label: 'Status', value: tx.status },
                ].map(({ label, value }) => (
                  <Grid item xs={12} sm={6} key={label}>
                    <Box>
                      <Typography variant="caption" color="text.secondary" sx={{ textTransform: 'uppercase', letterSpacing: '0.05em', fontWeight: 500 }}>
                        {label}
                      </Typography>
                      <Typography variant="body2" fontWeight={500} sx={{ mt: 0.25, wordBreak: 'break-all' }}>
                        {value}
                      </Typography>
                    </Box>
                  </Grid>
                ))}
              </Grid>
            </Paper>

            {/* Actions */}
            <Box display="flex" justifyContent="flex-end" gap={2} flexWrap="wrap">
              <Button
                variant="outlined"
                startIcon={<DownloadIcon />}
                onClick={() => downloadTransactionReceipt(tx)}
              >
                Download Receipt
              </Button>
              {tx.status === 'COMPLETED' && (
                <Button
                  variant="outlined"
                  color="warning"
                  startIcon={<UndoIcon />}
                  onClick={() => setReverseOpen(true)}
                >
                  Reverse Transaction
                </Button>
              )}
            </Box>

            {reverseMutation.isSuccess && (
              <Alert severity="success" sx={{ mt: 2, borderRadius: 2 }}>
                Transaction reversed successfully.
              </Alert>
            )}
          </>
        )}

        {/* Reversal dialog */}
        <Dialog open={reverseOpen} onClose={() => setReverseOpen(false)} maxWidth="xs" fullWidth>
          <DialogTitle>Reverse Transaction</DialogTitle>
          <DialogContent>
            <DialogContentText sx={{ mb: 2 }}>
              Please provide a reason for reversing this transaction. This action will reverse the debit/credit on the affected accounts.
            </DialogContentText>
            <TextField
              fullWidth
              multiline
              rows={3}
              label="Reason"
              value={reverseReason}
              onChange={(e) => setReverseReason(e.target.value)}
              placeholder="e.g. Customer request, duplicate transaction"
            />
            {reverseMutation.isError && (
              <Alert severity="error" sx={{ mt: 2 }}>
                {(reverseMutation.error as Error)?.message ?? 'Failed to reverse transaction.'}
              </Alert>
            )}
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={() => setReverseOpen(false)}>Cancel</Button>
            <Button
              variant="contained"
              color="warning"
              onClick={() => reverseMutation.mutate()}
              disabled={!reverseReason.trim() || reverseMutation.isPending}
            >
              {reverseMutation.isPending ? 'Reversing…' : 'Confirm Reversal'}
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </MainLayout>
  );
};

export default TransactionDetailPage;
