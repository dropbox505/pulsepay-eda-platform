import React from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  Grid,
  Paper,
  Skeleton,
  Typography,
} from '@mui/material';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import AccountBalanceWalletIcon from '@mui/icons-material/AccountBalanceWallet';
import VerifiedUserIcon from '@mui/icons-material/VerifiedUser';
import ReceiptIcon from '@mui/icons-material/Receipt';
import ContentCopyIcon from '@mui/icons-material/ContentCopy';
import SendIcon from '@mui/icons-material/Send';
import PauseCircleIcon from '@mui/icons-material/PauseCircle';
import CancelIcon from '@mui/icons-material/Cancel';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { getAccount, updateAccountStatus } from '../api/accountApi';
import { getKycStatus } from '../api/kycApi';
import MainLayout from '../components/Layout/MainLayout';
import AccountStatusChip from '../components/Account/AccountStatusChip';
import KycStatusStepper from '../components/Account/KycStatusStepper';
import type { AccountResponse, KycStatusResponse } from '../types';
import { useAuth } from '../hooks/useAuth';

function formatCurrency(amount: number, currency = 'USD'): string {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(amount);
}

function formatDateTime(dateStr: string): string {
  return new Intl.DateTimeFormat('en-US', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(dateStr));
}

const AccountDetailPage: React.FC = () => {
  const { accountId } = useParams<{ accountId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { isAdmin } = useAuth();
  const [copied, setCopied] = React.useState(false);

  const statusMutation = useMutation({
    mutationFn: (status: 'ACTIVE' | 'SUSPENDED' | 'CLOSED') =>
      updateAccountStatus(accountId!, status),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['account', accountId] });
      queryClient.invalidateQueries({ queryKey: ['accounts'] });
    },
  });

  const {
    data: account,
    isLoading: accountLoading,
    error: accountError,
  } = useQuery<AccountResponse>({
    queryKey: ['account', accountId],
    queryFn: () => getAccount(accountId!),
    enabled: Boolean(accountId),
    staleTime: 60_000,
  });

  const { data: kycStatus } = useQuery<KycStatusResponse>({
    queryKey: ['kycStatus', accountId],
    queryFn: () => getKycStatus(accountId!),
    enabled: Boolean(accountId),
    staleTime: 30_000,
    retry: false,
  });

  const handleCopyAccountNumber = () => {
    if (account?.accountNumber) {
      navigator.clipboard.writeText(account.accountNumber);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  if (accountLoading) {
    return (
      <MainLayout>
        <Box>
          <Skeleton variant="rounded" height={200} sx={{ mb: 3, borderRadius: 3 }} />
          <Grid container spacing={3}>
            <Grid item xs={12} md={7}>
              <Skeleton variant="rounded" height={300} sx={{ borderRadius: 3 }} />
            </Grid>
            <Grid item xs={12} md={5}>
              <Skeleton variant="rounded" height={300} sx={{ borderRadius: 3 }} />
            </Grid>
          </Grid>
        </Box>
      </MainLayout>
    );
  }

  if (accountError || !account) {
    return (
      <MainLayout>
        <Alert severity="error" sx={{ borderRadius: 2 }}>
          Failed to load account details. Please try again.
        </Alert>
      </MainLayout>
    );
  }

  return (
    <MainLayout>
      <Box>
        <Box display="flex" alignItems="center" gap={1} mb={3}>
          <Button
            variant="text"
            startIcon={<ArrowBackIcon />}
            onClick={() => navigate('/dashboard')}
            sx={{ color: 'text.secondary' }}
          >
            Back to Dashboard
          </Button>
        </Box>

        {/* Account Hero Card */}
        <Card
          sx={{
            background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
            color: '#fff',
            mb: 3,
            borderRadius: 3,
          }}
        >
          <CardContent sx={{ p: { xs: 3, sm: 4 } }}>
            <Grid container spacing={3} alignItems="center">
              <Grid item xs={12} sm={8}>
                <Box display="flex" alignItems="center" gap={1.5} mb={1}>
                  <Chip
                    label={account.accountType}
                    sx={{
                      bgcolor: 'rgba(255,255,255,0.15)',
                      color: '#fff',
                      fontWeight: 700,
                      fontSize: '0.75rem',
                    }}
                  />
                  <AccountStatusChip status={account.accountStatus} size="small" />
                </Box>
                <Box display="flex" alignItems="center" gap={1} mb={1}>
                  <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.75)' }}>
                    {account.accountNumber}
                  </Typography>
                  <Button
                    size="small"
                    onClick={handleCopyAccountNumber}
                    sx={{
                      minWidth: 0,
                      p: 0.5,
                      color: 'rgba(255,255,255,0.65)',
                      '&:hover': { color: '#fff' },
                    }}
                  >
                    <ContentCopyIcon sx={{ fontSize: 14 }} />
                  </Button>
                  {copied && (
                    <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.75)' }}>
                      Copied!
                    </Typography>
                  )}
                </Box>
                <Typography variant="h3" fontWeight={700}>
                  {formatCurrency(account.balance, account.currency)}
                </Typography>
                <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.65)', mt: 0.5 }}>
                  Available Balance
                </Typography>
              </Grid>
              <Grid item xs={12} sm={4} textAlign="right">
                <AccountBalanceWalletIcon sx={{ fontSize: 72, color: 'rgba(255,255,255,0.15)' }} />
              </Grid>
            </Grid>
          </CardContent>
        </Card>

        <Grid container spacing={3}>
          {/* Account Info */}
          <Grid item xs={12} md={7}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Account Information
              </Typography>
              <Divider sx={{ mb: 2 }} />
              <Grid container spacing={2}>
                {[
                  { label: 'Account ID', value: account.accountId },
                  { label: 'Account Number', value: account.accountNumber },
                  { label: 'Account Type', value: account.accountType },
                  { label: 'Currency', value: account.currency },
                  { label: 'Status', value: <AccountStatusChip status={account.accountStatus} /> },
                  { label: 'Created', value: formatDateTime(account.createdAt) },
                  { label: 'Last Updated', value: formatDateTime(account.updatedAt) },
                  { label: 'Customer', value: `${account.customer.firstName} ${account.customer.lastName}` },
                  { label: 'Email', value: account.customer.email },
                  { label: 'Phone', value: account.customer.phone },
                ].map(({ label, value }) => (
                  <Grid item xs={12} sm={6} key={label}>
                    <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
                      {label}
                    </Typography>
                    {typeof value === 'string' ? (
                      <Typography variant="body2" fontWeight={500} sx={{ wordBreak: 'break-all' }}>
                        {value}
                      </Typography>
                    ) : (
                      value
                    )}
                  </Grid>
                ))}
              </Grid>
            </Paper>

            {/* Transaction History Placeholder */}
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Box display="flex" justifyContent="space-between" alignItems="center" mb={2}>
                <Typography variant="h6" fontWeight={600}>
                  Transaction History
                </Typography>
                <Button
                  size="small"
                  startIcon={<ReceiptIcon />}
                  variant="outlined"
                  onClick={() => navigate('/transactions')}
                >
                  View All
                </Button>
              </Box>
              <Divider sx={{ mb: 2 }} />
              <Box
                sx={{
                  textAlign: 'center',
                  py: 4,
                  color: 'text.secondary',
                }}
              >
                <ReceiptIcon sx={{ fontSize: 48, opacity: 0.3, mb: 1 }} />
                <Typography variant="body2">
                  Transaction history will appear here once your account is active.
                </Typography>
              </Box>
            </Paper>
          </Grid>

          {/* KYC Status */}
          <Grid item xs={12} md={5}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Box display="flex" justifyContent="space-between" alignItems="center" mb={2}>
                <Typography variant="h6" fontWeight={600}>
                  KYC Status
                </Typography>
                <Button
                  size="small"
                  startIcon={<VerifiedUserIcon />}
                  variant="outlined"
                  onClick={() => navigate(`/kyc/${accountId}`)}
                >
                  Details
                </Button>
              </Box>
              <Divider sx={{ mb: 2 }} />

              {kycStatus ? (
                <>
                  <Box sx={{ mb: 2 }}>
                    <KycStatusStepper kycStatus={kycStatus} />
                  </Box>

                  {kycStatus.riskScore !== undefined && (
                    <Box
                      sx={{
                        bgcolor: '#F8FAFC',
                        borderRadius: 2,
                        p: 2,
                        mt: 2,
                      }}
                    >
                      <Typography variant="caption" color="text.secondary">
                        Risk Score
                      </Typography>
                      <Box display="flex" alignItems="center" gap={2} mt={0.5}>
                        <Typography variant="h5" fontWeight={700} color={
                          kycStatus.riskScore < 30 ? 'success.main' :
                          kycStatus.riskScore < 60 ? 'warning.main' :
                          'error.main'
                        }>
                          {kycStatus.riskScore}
                        </Typography>
                        <Chip
                          label={kycStatus.riskLevel}
                          size="small"
                          color={
                            kycStatus.riskLevel === 'LOW' ? 'success' :
                            kycStatus.riskLevel === 'MEDIUM' ? 'warning' :
                            'error'
                          }
                          sx={{ fontWeight: 700 }}
                        />
                      </Box>
                    </Box>
                  )}
                </>
              ) : (
                <Box textAlign="center" py={3}>
                  <VerifiedUserIcon sx={{ fontSize: 48, color: '#B0BEC5', mb: 1 }} />
                  <Typography variant="body2" color="text.secondary">
                    KYC verification will begin shortly
                  </Typography>
                </Box>
              )}
            </Paper>

            {/* Quick Actions */}
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Actions
              </Typography>
              <Divider sx={{ mb: 2 }} />
              <Box display="flex" flexDirection="column" gap={1.5}>
                <Button
                  variant="contained"
                  fullWidth
                  startIcon={<SendIcon />}
                  onClick={() => navigate('/transactions/new')}
                  disabled={account.accountStatus !== 'ACTIVE'}
                >
                  Send Money
                </Button>
                <Button
                  variant="outlined"
                  fullWidth
                  startIcon={<VerifiedUserIcon />}
                  onClick={() => navigate(`/kyc/${accountId}`)}
                >
                  View KYC Status
                </Button>
                <Button
                  variant="outlined"
                  fullWidth
                  startIcon={<ReceiptIcon />}
                  onClick={() => navigate(`/audit/${accountId}`)}
                >
                  Audit Trail
                </Button>
                {isAdmin && account.accountStatus === 'ACTIVE' && (
                  <Button
                    variant="outlined"
                    color="warning"
                    fullWidth
                    startIcon={<PauseCircleIcon />}
                    onClick={() => statusMutation.mutate('SUSPENDED')}
                    disabled={statusMutation.isPending}
                  >
                    Suspend Account
                  </Button>
                )}
                {isAdmin && account.accountStatus !== 'CLOSED' && (
                  <Button
                    variant="outlined"
                    color="error"
                    fullWidth
                    startIcon={<CancelIcon />}
                    onClick={() => {
                      if (window.confirm('Close this account? This lifecycle action is irreversible.')) {
                        statusMutation.mutate('CLOSED');
                      }
                    }}
                    disabled={statusMutation.isPending}
                  >
                    Close Account
                  </Button>
                )}
              </Box>
            </Paper>
          </Grid>
        </Grid>
      </Box>
    </MainLayout>
  );
};

export default AccountDetailPage;
