import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Divider,
  FormControl,
  FormHelperText,
  Grid,
  InputAdornment,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Step,
  StepLabel,
  Stepper,
  TextField,
  Typography,
} from '@mui/material';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import ErrorIcon from '@mui/icons-material/Error';
import SendIcon from '@mui/icons-material/Send';
import SwapHorizIcon from '@mui/icons-material/SwapHoriz';
import AddCircleIcon from '@mui/icons-material/AddCircle';
import RemoveCircleIcon from '@mui/icons-material/RemoveCircle';
import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import TrendingUpIcon from '@mui/icons-material/TrendingUp';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { getAccountsByCustomer } from '../api/accountApi';
import { initiateTransaction } from '../api/transactionApi';
import { useAuth } from '../hooks/useAuth';
import MainLayout from '../components/Layout/MainLayout';
import type { TransactionType } from '../types';

const schema = z
  .object({
    type: z.enum([
      'DEPOSIT',
      'WITHDRAWAL',
      'TRANSFER',
      'BILL_PAYMENT',
      'LOAN_PAYMENT',
      'INTEREST_CREDIT',
    ]),
    sourceAccountId: z.string().min(1, 'Select a source account'),
    sourceAccountNumber: z.string().min(1),
    targetAccountId: z.string().optional(),
    targetAccountNumber: z.string().optional(),
    amount: z.coerce
      .number({ invalid_type_error: 'Enter a valid amount' })
      .positive('Amount must be positive')
      .max(1_000_000, 'Exceeds single-transfer limit of ₹10,00,000'),
    currency: z.string().default('INR'),
    description: z.string().max(500).optional(),
    channel: z
      .enum(['MOBILE_APP', 'WEB', 'API', 'BRANCH', 'ATM'])
      .default('WEB'),
  })
  .superRefine((val, ctx) => {
    if (val.type === 'TRANSFER' && !val.targetAccountId) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: 'Target account ID is required for transfers',
        path: ['targetAccountId'],
      });
    }
  });

type FormValues = z.infer<typeof schema>;

const txTypeOptions: Array<{ value: TransactionType; label: string; icon: React.ReactNode; color: string }> = [
  { value: 'TRANSFER',        label: 'Transfer',         icon: <SwapHorizIcon />,       color: '#1565C0' },
  { value: 'DEPOSIT',         label: 'Deposit',          icon: <AddCircleIcon />,       color: '#2E7D32' },
  { value: 'WITHDRAWAL',      label: 'Withdrawal',       icon: <RemoveCircleIcon />,    color: '#C62828' },
  { value: 'BILL_PAYMENT',    label: 'Bill Payment',     icon: <ReceiptLongIcon />,     color: '#0277BD' },
  { value: 'LOAN_PAYMENT',    label: 'Loan Payment',     icon: <AccountBalanceIcon />,  color: '#6A1B9A' },
  { value: 'INTEREST_CREDIT', label: 'Interest Credit',  icon: <TrendingUpIcon />,      color: '#2E7D32' },
];

function formatCurrency(amount: number, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
}

const steps = ['Transaction Details', 'Review', 'Result'];

const NewTransactionPage: React.FC = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [activeStep, setActiveStep] = useState(0);
  const [resultTxId, setResultTxId] = useState<string | null>(null);
  const [resultRef, setResultRef] = useState<string | null>(null);

  const { data: accounts } = useQuery({
    queryKey: ['accounts', user?.customerId],
    queryFn: () => getAccountsByCustomer(user!.customerId),
    enabled: Boolean(user?.customerId),
    staleTime: 60_000,
  });

  const {
    control,
    handleSubmit,
    watch,
    setValue,
    getValues,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      type: 'TRANSFER',
      sourceAccountId: '',
      sourceAccountNumber: '',
      currency: 'INR',
      channel: 'WEB',
    },
  });

  const selectedType = watch('type');
  const sourceAccountId = watch('sourceAccountId');

  const mutation = useMutation({
    mutationFn: (values: FormValues) =>
      initiateTransaction({
        idempotencyKey: crypto.randomUUID(),
        sourceAccountId: values.sourceAccountId,
        sourceAccountNumber: values.sourceAccountNumber,
        targetAccountId: values.targetAccountId,
        targetAccountNumber: values.targetAccountNumber,
        amount: values.amount,
        currency: values.currency,
        type: values.type,
        description: values.description,
        channel: values.channel,
      }),
    onSuccess: (tx) => {
      setResultTxId(tx.id);
      setResultRef(tx.referenceNumber);
      setActiveStep(2);
    },
    onError: () => {
      setActiveStep(2);
    },
  });

  const onReview = handleSubmit(() => setActiveStep(1));

  const onConfirm = () => {
    const values = getValues();
    mutation.mutate(values);
  };

  const selectedAccount = accounts?.find((a) => a.accountId === sourceAccountId);

  return (
    <MainLayout>
      <Box maxWidth={700} mx="auto">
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
          <Box display="flex" alignItems="center" gap={1.5}>
            <SendIcon sx={{ fontSize: 28 }} />
            <Box>
              <Typography variant="h5" fontWeight={700}>New Transaction</Typography>
              <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.75)' }}>
                Transfers, deposits, payments and more
              </Typography>
            </Box>
          </Box>
        </Box>

        {/* Stepper */}
        <Paper elevation={0} sx={{ p: 3, mb: 3, borderRadius: 3, border: '1px solid #E8EBF0' }}>
          <Stepper activeStep={activeStep} alternativeLabel>
            {steps.map((label) => (
              <Step key={label}>
                <StepLabel>{label}</StepLabel>
              </Step>
            ))}
          </Stepper>
        </Paper>

        {/* Step 1 — Details */}
        {activeStep === 0 && (
          <Paper elevation={0} sx={{ p: 3, borderRadius: 3, border: '1px solid #E8EBF0' }}>
            <Typography variant="h6" fontWeight={600} gutterBottom>Transaction Details</Typography>
            <Divider sx={{ mb: 3 }} />

            {/* Transaction type selector */}
            <Typography variant="subtitle2" color="text.secondary" gutterBottom>
              Transaction Type
            </Typography>
            <Grid container spacing={1.5} sx={{ mb: 3 }}>
              {txTypeOptions.map((opt) => {
                const isSelected = selectedType === opt.value;
                return (
                  <Grid item xs={6} sm={4} key={opt.value}>
                    <Card
                      variant="outlined"
                      onClick={() => setValue('type', opt.value)}
                      sx={{
                        cursor: 'pointer',
                        borderColor: isSelected ? opt.color : '#E8EBF0',
                        bgcolor: isSelected ? `${opt.color}10` : '#fff',
                        transition: 'all 0.15s',
                        '&:hover': { borderColor: opt.color, bgcolor: `${opt.color}08` },
                      }}
                    >
                      <CardContent sx={{ p: '12px !important', textAlign: 'center' }}>
                        <Box sx={{ color: opt.color, mb: 0.5, '& svg': { fontSize: 28 } }}>
                          {opt.icon}
                        </Box>
                        <Typography variant="caption" fontWeight={isSelected ? 700 : 400} sx={{ color: isSelected ? opt.color : 'text.secondary' }}>
                          {opt.label}
                        </Typography>
                      </CardContent>
                    </Card>
                  </Grid>
                );
              })}
            </Grid>

            <Grid container spacing={2.5}>
              {/* Source account */}
              <Grid item xs={12}>
                <Controller
                  name="sourceAccountId"
                  control={control}
                  render={({ field }) => (
                    <FormControl fullWidth error={Boolean(errors.sourceAccountId)}>
                      <InputLabel>Source Account</InputLabel>
                      <Select
                        {...field}
                        label="Source Account"
                        onChange={(e) => {
                          field.onChange(e);
                          const acc = accounts?.find((a) => a.accountId === e.target.value);
                          if (acc) setValue('sourceAccountNumber', acc.accountNumber);
                        }}
                      >
                        {(accounts ?? []).filter((acc) => acc.accountStatus === 'ACTIVE').map((acc) => (
                          <MenuItem key={acc.accountId} value={acc.accountId}>
                            {acc.accountNumber} — {formatCurrency(acc.balance, acc.currency)} ({acc.accountType})
                          </MenuItem>
                        ))}
                      </Select>
                      {errors.sourceAccountId && (
                        <FormHelperText>{errors.sourceAccountId.message}</FormHelperText>
                      )}
                    </FormControl>
                  )}
                />
              </Grid>

              {/* Target account (transfer only) */}
              {selectedType === 'TRANSFER' && (
                <>
                  <Grid item xs={12} sm={6}>
                    <Controller
                      name="targetAccountId"
                      control={control}
                      render={({ field }) => (
                        <TextField
                          {...field}
                          fullWidth
                          label="Target Account ID"
                          placeholder="UUID of recipient account"
                          error={Boolean(errors.targetAccountId)}
                          helperText={errors.targetAccountId?.message ?? 'Required for the backend ledger entry'}
                        />
                      )}
                    />
                  </Grid>
                  <Grid item xs={12} sm={6}>
                    <Controller
                      name="targetAccountNumber"
                      control={control}
                      render={({ field }) => (
                        <TextField
                          {...field}
                          fullWidth
                          label="Target Account Number (optional)"
                          placeholder="Recipient display account number"
                        />
                      )}
                    />
                  </Grid>
                </>
              )}

              {/* Amount */}
              <Grid item xs={12} sm={6}>
                <Controller
                  name="amount"
                  control={control}
                  render={({ field }) => (
                    <TextField
                      {...field}
                      fullWidth
                      label="Amount"
                      type="number"
                      inputProps={{ min: 0.01, step: 0.01 }}
                      InputProps={{
                        startAdornment: <InputAdornment position="start">₹</InputAdornment>,
                      }}
                      error={Boolean(errors.amount)}
                      helperText={errors.amount?.message}
                    />
                  )}
                />
              </Grid>

              {/* Currency */}
              <Grid item xs={12} sm={6}>
                <Controller
                  name="currency"
                  control={control}
                  render={({ field }) => (
                    <FormControl fullWidth>
                      <InputLabel>Currency</InputLabel>
                      <Select {...field} label="Currency">
                        <MenuItem value="INR">INR — Indian Rupee</MenuItem>
                        <MenuItem value="USD">USD — US Dollar</MenuItem>
                        <MenuItem value="EUR">EUR — Euro</MenuItem>
                      </Select>
                    </FormControl>
                  )}
                />
              </Grid>

              {/* Description */}
              <Grid item xs={12}>
                <Controller
                  name="description"
                  control={control}
                  render={({ field }) => (
                    <TextField
                      {...field}
                      fullWidth
                      label="Description (optional)"
                      placeholder="What is this transaction for?"
                      multiline
                      rows={2}
                    />
                  )}
                />
              </Grid>
            </Grid>

            <Box display="flex" justifyContent="flex-end" mt={3}>
              <Button variant="contained" size="large" onClick={onReview}>
                Review Transaction
              </Button>
            </Box>
          </Paper>
        )}

        {/* Step 2 — Review */}
        {activeStep === 1 && (
          <Paper elevation={0} sx={{ p: 3, borderRadius: 3, border: '1px solid #E8EBF0' }}>
            <Typography variant="h6" fontWeight={600} gutterBottom>Review Transaction</Typography>
            <Divider sx={{ mb: 3 }} />

            <Card variant="outlined" sx={{ borderRadius: 2, mb: 3 }}>
              <CardContent>
                {[
                  ['Type', getValues('type').replace(/_/g, ' ')],
                  ['From', `${selectedAccount?.accountNumber ?? ''} (${selectedAccount?.accountType ?? ''})`],
                  ['To', getValues('targetAccountNumber') || getValues('targetAccountId') || '—'],
                  ['Amount', formatCurrency(Number(getValues('amount')) || 0, getValues('currency'))],
                  ['Currency', getValues('currency')],
                  ['Description', getValues('description') || '—'],
                  ['Channel', getValues('channel')],
                ].map(([label, value]) => (
                  <Box key={label} display="flex" justifyContent="space-between" py={1} sx={{ borderBottom: '1px solid #F0F2F5', '&:last-child': { borderBottom: 'none' } }}>
                    <Typography variant="body2" color="text.secondary">{label}</Typography>
                    <Typography variant="body2" fontWeight={500}>{value}</Typography>
                  </Box>
                ))}
              </CardContent>
            </Card>

            <Alert severity="info" sx={{ mb: 3, borderRadius: 2 }}>
              Please verify the transaction details before confirming. This action cannot be undone once completed.
            </Alert>

            <Box display="flex" justifyContent="space-between">
              <Button variant="outlined" onClick={() => setActiveStep(0)}>
                Back
              </Button>
              <Button
                variant="contained"
                color="primary"
                size="large"
                onClick={onConfirm}
                disabled={mutation.isPending}
              >
                {mutation.isPending ? 'Processing…' : 'Confirm & Submit'}
              </Button>
            </Box>
          </Paper>
        )}

        {/* Step 3 — Result */}
        {activeStep === 2 && (
          <Paper elevation={0} sx={{ p: 4, borderRadius: 3, border: '1px solid #E8EBF0', textAlign: 'center' }}>
            {mutation.isSuccess ? (
              <>
                <CheckCircleIcon sx={{ fontSize: 72, color: '#2E7D32', mb: 2 }} />
                <Typography variant="h5" fontWeight={700} color="success.main" gutterBottom>
                  Transaction Successful!
                </Typography>
                <Typography variant="body1" color="text.secondary" sx={{ mb: 1 }}>
                  Your transaction has been initiated successfully.
                </Typography>
                <Typography variant="body2" sx={{ fontFamily: 'monospace', bgcolor: '#F8FAFC', p: 1.5, borderRadius: 2, mb: 3, display: 'inline-block' }}>
                  Ref: {resultRef}
                </Typography>
                <Box display="flex" gap={2} justifyContent="center" flexWrap="wrap">
                  <Button
                    variant="contained"
                    onClick={() => resultTxId && navigate(`/transactions/${resultTxId}`)}
                  >
                    View Transaction
                  </Button>
                  <Button
                    variant="outlined"
                    onClick={() => { mutation.reset(); setActiveStep(0); setResultTxId(null); setResultRef(null); }}
                  >
                    New Transaction
                  </Button>
                </Box>
              </>
            ) : (
              <>
                <ErrorIcon sx={{ fontSize: 72, color: '#C62828', mb: 2 }} />
                <Typography variant="h5" fontWeight={700} color="error.main" gutterBottom>
                  Transaction Failed
                </Typography>
                <Typography variant="body1" color="text.secondary" sx={{ mb: 3 }}>
                  {(mutation.error as Error)?.message ?? 'An unexpected error occurred. Please try again.'}
                </Typography>
                <Button
                  variant="contained"
                  color="error"
                  onClick={() => { mutation.reset(); setActiveStep(0); }}
                >
                  Try Again
                </Button>
              </>
            )}
          </Paper>
        )}
      </Box>
    </MainLayout>
  );
};

export default NewTransactionPage;
