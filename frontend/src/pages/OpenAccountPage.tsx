import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Checkbox,
  CircularProgress,
  Divider,
  FormControlLabel,
  FormHelperText,
  Grid,
  InputAdornment,
  MenuItem,
  Paper,
  TextField,
  Typography,
} from '@mui/material';
import SavingsIcon from '@mui/icons-material/Savings';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import CreditCardIcon from '@mui/icons-material/CreditCard';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { openAccountSchema, type OpenAccountFormData } from '../schemas/validationSchemas';
import { openAccount } from '../api/accountApi';
import { useAuth } from '../hooks/useAuth';
import MainLayout from '../components/Layout/MainLayout';
import type { AccountType, AccountResponse } from '../types';

interface AccountTypeOption {
  type: AccountType;
  label: string;
  description: string;
  features: string[];
  icon: React.ReactNode;
  color: string;
  minDeposit: number;
}

const accountTypes: AccountTypeOption[] = [
  {
    type: 'SAVINGS',
    label: 'Savings Account',
    description: 'Earn competitive interest on your deposits',
    features: ['High interest rate', 'No monthly fees', 'Free transfers', 'FDIC insured'],
    icon: <SavingsIcon sx={{ fontSize: 32 }} />,
    color: '#2E7D32',
    minDeposit: 100,
  },
  {
    type: 'CHECKING',
    label: 'Checking Account',
    description: 'Everyday banking with unlimited transactions',
    features: ['Unlimited transactions', 'Debit card included', 'Online banking', 'Overdraft protection'],
    icon: <CreditCardIcon sx={{ fontSize: 32 }} />,
    color: '#1A237E',
    minDeposit: 100,
  },
  {
    type: 'CURRENT',
    label: 'Current Account',
    description: 'Business-grade account for high-volume transactions',
    features: ['High transaction limits', 'Business tools', 'Priority support', 'Multi-user access'],
    icon: <AccountBalanceIcon sx={{ fontSize: 32 }} />,
    color: '#7B1FA2',
    minDeposit: 500,
  },
];

const CURRENCIES = ['USD', 'EUR', 'GBP', 'CAD', 'AUD', 'JPY'];

const OpenAccountPage: React.FC = () => {
  const [openedAccount, setOpenedAccount] = useState<AccountResponse | null>(null);
  const navigate = useNavigate();
  const { user } = useAuth();

  const {
    control,
    register,
    handleSubmit,
    watch,
    setValue,
    formState: { errors },
  } = useForm<OpenAccountFormData>({
    resolver: zodResolver(openAccountSchema),
    defaultValues: {
      accountType: undefined,
      initialDeposit: 100,
      currency: 'USD',
      termsAccepted: false,
    },
  });

  const selectedType = watch('accountType');
  const selectedTypeObj = accountTypes.find((t) => t.type === selectedType);

  const openAccountMutation = useMutation({
    mutationFn: (data: OpenAccountFormData) =>
      openAccount({
        customerId: user!.customerId,
        firstName: user!.firstName,
        lastName: user!.lastName,
        email: user!.email,
        phone: '',
        dateOfBirth: '',
        nationalId: '',
        address: '',
        accountType: data.accountType,
        initialDeposit: data.initialDeposit,
        currency: data.currency,
      }),
    onSuccess: (response) => {
      setOpenedAccount(response);
    },
  });

  const onSubmit = (data: OpenAccountFormData) => {
    openAccountMutation.mutate(data);
  };

  if (openedAccount) {
    return (
      <MainLayout>
        <Box maxWidth={600} mx="auto" py={4}>
          <Paper elevation={2} sx={{ p: 5, borderRadius: 3, textAlign: 'center' }}>
            <CheckCircleIcon sx={{ fontSize: 80, color: 'success.main', mb: 2 }} />
            <Typography variant="h4" fontWeight={700} color="primary" gutterBottom>
              Account Opened!
            </Typography>
            <Typography variant="body1" color="text.secondary" sx={{ mb: 3 }}>
              Your new account has been successfully created. KYC verification is pending.
            </Typography>

            <Box sx={{ bgcolor: '#F8FAFC', borderRadius: 2, p: 3, mb: 4, textAlign: 'left' }}>
              <Grid container spacing={2}>
                {[
                  { label: 'Account Number', value: openedAccount.accountNumber },
                  { label: 'Account Type', value: openedAccount.accountType },
                  { label: 'Balance', value: `${openedAccount.currency} ${openedAccount.balance.toFixed(2)}` },
                  { label: 'Status', value: openedAccount.accountStatus },
                ].map(({ label, value }) => (
                  <Grid item xs={6} key={label}>
                    <Typography variant="caption" color="text.secondary">{label}</Typography>
                    <Typography variant="body2" fontWeight={600}>{value}</Typography>
                  </Grid>
                ))}
              </Grid>
            </Box>

            <Alert severity="info" sx={{ textAlign: 'left', mb: 3, borderRadius: 2 }}>
              <Typography variant="body2" fontWeight={600} gutterBottom>Next Steps</Typography>
              <Typography variant="body2">
                1. KYC verification will begin automatically within 24 hours.
              </Typography>
              <Typography variant="body2">
                2. You will receive an email/SMS notification once approved.
              </Typography>
              <Typography variant="body2">
                3. Track your KYC status from the account detail page.
              </Typography>
            </Alert>

            <Box display="flex" gap={2} justifyContent="center">
              <Button
                variant="outlined"
                onClick={() => navigate('/dashboard')}
              >
                Back to Dashboard
              </Button>
              <Button
                variant="contained"
                onClick={() => navigate(`/kyc/${openedAccount.accountId}`)}
              >
                Track KYC Status
              </Button>
            </Box>
          </Paper>
        </Box>
      </MainLayout>
    );
  }

  return (
    <MainLayout>
      <Box maxWidth={800} mx="auto">
        <Box display="flex" alignItems="center" gap={1} mb={3}>
          <Button
            variant="text"
            startIcon={<ArrowBackIcon />}
            onClick={() => navigate('/dashboard')}
            sx={{ color: 'text.secondary' }}
          >
            Back
          </Button>
        </Box>

        <Typography variant="h4" fontWeight={700} color="primary" gutterBottom>
          Open New Account
        </Typography>
        <Typography variant="body1" color="text.secondary" sx={{ mb: 4 }}>
          Choose the account type that fits your financial needs.
        </Typography>

        <Box component="form" onSubmit={handleSubmit(onSubmit)}>
          {/* Account Type Selection */}
          <Typography variant="h6" fontWeight={600} gutterBottom>
            Select Account Type
          </Typography>
          <Grid container spacing={2.5} sx={{ mb: 4 }}>
            {accountTypes.map((option) => {
              const isSelected = selectedType === option.type;
              return (
                <Grid item xs={12} sm={4} key={option.type}>
                  <Card
                    onClick={() => setValue('accountType', option.type, { shouldValidate: true })}
                    sx={{
                      cursor: 'pointer',
                      border: isSelected ? `2px solid ${option.color}` : '2px solid #E8EBF0',
                      bgcolor: isSelected ? `${option.color}06` : '#fff',
                      transition: 'all 0.2s',
                      '&:hover': {
                        border: `2px solid ${option.color}`,
                        bgcolor: `${option.color}04`,
                        transform: 'translateY(-2px)',
                        boxShadow: `0 8px 24px ${option.color}20`,
                      },
                      boxShadow: isSelected ? `0 4px 20px ${option.color}30` : undefined,
                    }}
                  >
                    <CardContent sx={{ p: 2.5 }}>
                      <Box
                        sx={{
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'center',
                          width: 56,
                          height: 56,
                          borderRadius: 2,
                          bgcolor: `${option.color}18`,
                          color: option.color,
                          mb: 2,
                        }}
                      >
                        {option.icon}
                      </Box>
                      <Typography variant="h6" fontWeight={700} gutterBottom sx={{ color: option.color }}>
                        {option.label}
                      </Typography>
                      <Typography variant="body2" color="text.secondary" sx={{ mb: 2, minHeight: 40 }}>
                        {option.description}
                      </Typography>
                      <Divider sx={{ mb: 1.5 }} />
                      {option.features.map((f) => (
                        <Box key={f} display="flex" alignItems="center" gap={0.5} mb={0.5}>
                          <CheckCircleIcon sx={{ fontSize: 14, color: 'success.main' }} />
                          <Typography variant="caption" color="text.secondary">{f}</Typography>
                        </Box>
                      ))}
                      <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1.5 }}>
                        Min. deposit: ${option.minDeposit}
                      </Typography>
                    </CardContent>
                  </Card>
                </Grid>
              );
            })}
          </Grid>
          {errors.accountType && (
            <FormHelperText error sx={{ mb: 2 }}>
              {errors.accountType.message}
            </FormHelperText>
          )}

          {/* Deposit & Currency */}
          <Typography variant="h6" fontWeight={600} gutterBottom>
            Initial Deposit
          </Typography>
          <Grid container spacing={2.5} sx={{ mb: 4 }}>
            <Grid item xs={12} sm={8}>
              <Controller
                name="initialDeposit"
                control={control}
                render={({ field }) => (
                  <TextField
                    {...field}
                    onChange={(e) => field.onChange(Number(e.target.value))}
                    label="Initial Deposit Amount"
                    type="number"
                    fullWidth
                    error={Boolean(errors.initialDeposit)}
                    helperText={errors.initialDeposit?.message ?? `Minimum ${selectedTypeObj ? `$${selectedTypeObj.minDeposit}` : '$100'}`}
                    InputProps={{
                      startAdornment: <InputAdornment position="start">$</InputAdornment>,
                    }}
                    inputProps={{ min: 100, step: 10 }}
                  />
                )}
              />
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField
                {...register('currency')}
                select
                label="Currency"
                fullWidth
                error={Boolean(errors.currency)}
                helperText={errors.currency?.message}
              >
                {CURRENCIES.map((c) => (
                  <MenuItem key={c} value={c}>{c}</MenuItem>
                ))}
              </TextField>
            </Grid>
          </Grid>

          {/* Terms */}
          <Paper
            variant="outlined"
            sx={{ p: 3, borderRadius: 2, bgcolor: '#FAFBFC', mb: 3 }}
          >
            <Typography variant="subtitle2" fontWeight={600} gutterBottom>
              Terms & Conditions
            </Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2, lineHeight: 1.7 }}>
              By opening an account, you agree to EDA Banking's Terms of Service and Privacy Policy.
              You confirm that all information provided is accurate and complete. Your account is
              subject to KYC verification. Funds are FDIC-insured up to $250,000. Standard fees
              and interest rates apply as per the account schedule.
            </Typography>
            <Controller
              name="termsAccepted"
              control={control}
              render={({ field }) => (
                <FormControlLabel
                  control={
                    <Checkbox
                      {...field}
                      checked={field.value}
                      color="primary"
                    />
                  }
                  label={
                    <Typography variant="body2" fontWeight={500}>
                      I agree to the Terms & Conditions and Privacy Policy
                    </Typography>
                  }
                />
              )}
            />
            {errors.termsAccepted && (
              <FormHelperText error>{errors.termsAccepted.message}</FormHelperText>
            )}
          </Paper>

          {openAccountMutation.isError && (
            <Alert severity="error" sx={{ mb: 3, borderRadius: 2 }}>
              {(openAccountMutation.error as Error).message || 'Failed to open account. Please try again.'}
            </Alert>
          )}

          <Box display="flex" gap={2}>
            <Button variant="outlined" size="large" onClick={() => navigate('/dashboard')} sx={{ px: 4 }}>
              Cancel
            </Button>
            <Button
              type="submit"
              variant="contained"
              size="large"
              disabled={openAccountMutation.isPending}
              sx={{ px: 6 }}
            >
              {openAccountMutation.isPending ? (
                <CircularProgress size={24} color="inherit" />
              ) : (
                'Open Account'
              )}
            </Button>
          </Box>
        </Box>
      </Box>
    </MainLayout>
  );
};

export default OpenAccountPage;
