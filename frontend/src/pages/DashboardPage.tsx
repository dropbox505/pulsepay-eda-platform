import React from 'react';
import {
  Alert,
  Avatar,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  Grid,
  LinearProgress,
  Paper,
  Skeleton,
  Typography,
} from '@mui/material';
import AccountBalanceWalletIcon from '@mui/icons-material/AccountBalanceWallet';
import AddCircleOutlineIcon from '@mui/icons-material/AddCircleOutline';
import ReceiptIcon from '@mui/icons-material/Receipt';
import TrendingUpIcon from '@mui/icons-material/TrendingUp';
import VerifiedUserIcon from '@mui/icons-material/VerifiedUser';
import AccessTimeIcon from '@mui/icons-material/AccessTime';
import SwapHorizIcon from '@mui/icons-material/SwapHoriz';
import SendIcon from '@mui/icons-material/Send';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { getAccountsByCustomer } from '../api/accountApi';
import { useAuth } from '../hooks/useAuth';
import MainLayout from '../components/Layout/MainLayout';
import AccountStatusChip from '../components/Account/AccountStatusChip';
import type { AccountResponse } from '../types';

function formatCurrency(amount: number, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
}

function formatDate(dateStr: string): string {
  return new Intl.DateTimeFormat('en-IN', { month: 'short', day: 'numeric', year: 'numeric' }).format(new Date(dateStr));
}

const KycProgressBar: React.FC<{ status: string }> = ({ status }) => {
  const progress: Record<string, number> = {
    PENDING: 10,
    KYC_PENDING: 25,
    KYC_IN_PROGRESS: 60,
    KYC_APPROVED: 100,
    ACTIVE: 100,
    KYC_REJECTED: 100,
  };
  const color: Record<string, 'primary' | 'success' | 'error' | 'warning'> = {
    KYC_REJECTED: 'error',
    ACTIVE: 'success',
    KYC_APPROVED: 'success',
  };
  const val = progress[status] ?? 10;
  const col = color[status] ?? 'primary';
  return (
    <Box>
      <Box display="flex" justifyContent="space-between" mb={0.5}>
        <Typography variant="caption" color="text.secondary">KYC Progress</Typography>
        <Typography variant="caption" fontWeight={600} color={`${col}.main`}>{val}%</Typography>
      </Box>
      <LinearProgress
        variant="determinate"
        value={val}
        color={col}
        sx={{ height: 6, borderRadius: 3 }}
      />
    </Box>
  );
};

const AccountCard: React.FC<{ account: AccountResponse }> = ({ account }) => {
  const navigate = useNavigate();
  return (
    <Card
      sx={{
        background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
        color: '#fff',
        cursor: 'pointer',
        transition: 'transform 0.2s, box-shadow 0.2s',
        '&:hover': { transform: 'translateY(-4px)', boxShadow: '0 12px 32px rgba(26,35,126,0.4)' },
      }}
      onClick={() => navigate(`/account/${account.accountId}`)}
    >
      <CardContent sx={{ p: 3 }}>
        <Box display="flex" justifyContent="space-between" alignItems="flex-start" mb={2}>
          <Box>
            <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.7)', textTransform: 'uppercase', letterSpacing: '0.08em' }}>
              {account.accountType} Account
            </Typography>
            <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.8)', mt: 0.25 }}>
              {account.accountNumber}
            </Typography>
          </Box>
          <AccountStatusChip status={account.accountStatus} size="small" />
        </Box>

        <Typography variant="h4" fontWeight={700} sx={{ mb: 2 }}>
          {formatCurrency(account.balance, account.currency)}
        </Typography>

        <Divider sx={{ borderColor: 'rgba(255,255,255,0.15)', mb: 2 }} />

        <Box>
          <KycProgressBar status={account.accountStatus} />
        </Box>

        <Box display="flex" justifyContent="space-between" alignItems="center" mt={2}>
          <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.6)' }}>
            Opened {formatDate(account.createdAt)}
          </Typography>
          <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.8)', fontWeight: 600 }}>
            {account.currency}
          </Typography>
        </Box>
      </CardContent>
    </Card>
  );
};

const StatCard: React.FC<{ title: string; value: string | number; icon: React.ReactNode; color: string; subtitle?: string }> = ({
  title, value, icon, color, subtitle
}) => (
  <Card>
    <CardContent sx={{ p: 2.5 }}>
      <Box display="flex" alignItems="center" justifyContent="space-between">
        <Box>
          <Typography variant="caption" color="text.secondary" fontWeight={500} sx={{ textTransform: 'uppercase', letterSpacing: '0.05em' }}>
            {title}
          </Typography>
          <Typography variant="h5" fontWeight={700} color="text.primary" sx={{ mt: 0.5 }}>
            {value}
          </Typography>
          {subtitle && (
            <Typography variant="caption" color="text.secondary">{subtitle}</Typography>
          )}
        </Box>
        <Avatar sx={{ bgcolor: `${color}18`, width: 48, height: 48 }}>
          <Box sx={{ color }}>{icon}</Box>
        </Avatar>
      </Box>
    </CardContent>
  </Card>
);

const DashboardPage: React.FC = () => {
  const navigate = useNavigate();
  const { user, fullName } = useAuth();

  const { data: accounts, isLoading, error } = useQuery<AccountResponse[]>({
    queryKey: ['accounts', user?.customerId],
    queryFn: () => getAccountsByCustomer(user!.customerId),
    enabled: Boolean(user?.customerId),
    staleTime: 60_000,
  });

  const totalBalance = accounts?.reduce((sum, acc) => sum + acc.balance, 0) ?? 0;
  const currency = accounts?.[0]?.currency ?? 'USD';
  const activeCount = accounts?.filter((a) => a.accountStatus === 'ACTIVE').length ?? 0;
  const kycPendingCount = accounts?.filter((a) => a.accountStatus.includes('KYC')).length ?? 0;

  const greeting = (): string => {
    const hour = new Date().getHours();
    if (hour < 12) return 'Good morning';
    if (hour < 17) return 'Good afternoon';
    return 'Good evening';
  };

  return (
    <MainLayout>
      <Box>
        {/* Welcome header */}
        <Box
          sx={{
            background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
            borderRadius: 3,
            p: { xs: 2.5, sm: 4 },
            mb: 3,
            color: '#fff',
            position: 'relative',
            overflow: 'hidden',
            '&::after': {
              content: '""',
              position: 'absolute',
              top: '-30%',
              right: '-5%',
              width: '300px',
              height: '300px',
              borderRadius: '50%',
              background: 'rgba(255,255,255,0.05)',
              pointerEvents: 'none',
            },
          }}
        >
          <Box display="flex" justifyContent="space-between" alignItems="flex-start" flexWrap="wrap" gap={2}>
            <Box>
              <Typography variant="h5" fontWeight={700} gutterBottom>
                {greeting()}, {user?.firstName ?? 'there'}!
              </Typography>
              <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.75)' }}>
                Welcome to your EDA Banking dashboard
              </Typography>
            </Box>
            <Box textAlign="right">
              <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.65)', display: 'block' }}>
                Total Portfolio
              </Typography>
              <Typography variant="h4" fontWeight={700}>
                {formatCurrency(totalBalance, currency)}
              </Typography>
            </Box>
          </Box>
        </Box>

        {/* Quick stats */}
        <Grid container spacing={2.5} sx={{ mb: 3 }}>
          <Grid item xs={12} sm={6} md={3}>
            <StatCard
              title="Total Balance"
              value={formatCurrency(totalBalance, currency)}
              icon={<AccountBalanceWalletIcon />}
              color="#1A237E"
              subtitle="Across all accounts"
            />
          </Grid>
          <Grid item xs={12} sm={6} md={3}>
            <StatCard
              title="Active Accounts"
              value={activeCount}
              icon={<VerifiedUserIcon />}
              color="#2E7D32"
              subtitle="Fully verified"
            />
          </Grid>
          <Grid item xs={12} sm={6} md={3}>
            <StatCard
              title="KYC Pending"
              value={kycPendingCount}
              icon={<AccessTimeIcon />}
              color="#EF6C00"
              subtitle="Awaiting verification"
            />
          </Grid>
          <Grid item xs={12} sm={6} md={3}>
            <StatCard
              title="Total Accounts"
              value={accounts?.length ?? 0}
              icon={<TrendingUpIcon />}
              color="#0277BD"
              subtitle="All account types"
            />
          </Grid>
        </Grid>

        <Grid container spacing={3}>
          {/* Accounts */}
          <Grid item xs={12} md={8}>
            <Box display="flex" justifyContent="space-between" alignItems="center" mb={2}>
              <Typography variant="h6" fontWeight={600}>
                Your Accounts
              </Typography>
              <Button
                variant="contained"
                size="small"
                startIcon={<AddCircleOutlineIcon />}
                onClick={() => navigate('/account/open')}
              >
                Open Account
              </Button>
            </Box>

            {isLoading && (
              <Grid container spacing={2}>
                {[1, 2].map((n) => (
                  <Grid item xs={12} sm={6} key={n}>
                    <Skeleton variant="rounded" height={200} sx={{ borderRadius: 2 }} />
                  </Grid>
                ))}
              </Grid>
            )}

            {error && (
              <Alert severity="error" sx={{ borderRadius: 2 }}>
                Failed to load accounts. Please refresh the page.
              </Alert>
            )}

            {accounts && accounts.length === 0 && (
              <Paper
                elevation={0}
                sx={{
                  p: 5,
                  textAlign: 'center',
                  borderRadius: 3,
                  border: '2px dashed #E0E4EC',
                  bgcolor: '#FAFBFC',
                }}
              >
                <AccountBalanceWalletIcon sx={{ fontSize: 56, color: '#B0BEC5', mb: 2 }} />
                <Typography variant="h6" color="text.secondary" gutterBottom>
                  No Accounts Yet
                </Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                  Open your first account to start banking with us.
                </Typography>
                <Button
                  variant="contained"
                  startIcon={<AddCircleOutlineIcon />}
                  onClick={() => navigate('/account/open')}
                >
                  Open First Account
                </Button>
              </Paper>
            )}

            {accounts && accounts.length > 0 && (
              <Grid container spacing={2}>
                {accounts.map((account) => (
                  <Grid item xs={12} sm={6} key={account.accountId}>
                    <AccountCard account={account} />
                  </Grid>
                ))}
              </Grid>
            )}
          </Grid>

          {/* Quick Actions & Activity */}
          <Grid item xs={12} md={4}>
            <Paper elevation={1} sx={{ p: 3, mb: 2.5, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Quick Actions
              </Typography>
              <Box display="flex" flexDirection="column" gap={1.5}>
                {[
                  { label: 'Send Money', icon: <SendIcon />, path: '/transactions/new', color: '#1565C0' },
                  { label: 'Transaction History', icon: <SwapHorizIcon />, path: '/transactions', color: '#2E7D32' },
                  { label: 'Open New Account', icon: <AddCircleOutlineIcon />, path: '/account/open', color: '#1A237E' },
                  { label: 'Analytics', icon: <TrendingUpIcon />, path: '/analytics', color: '#0277BD' },
                ].map((action) => (
                  <Button
                    key={action.label}
                    variant="outlined"
                    startIcon={<Box sx={{ color: action.color }}>{action.icon}</Box>}
                    onClick={() => navigate(action.path)}
                    fullWidth
                    sx={{
                      justifyContent: 'flex-start',
                      borderColor: '#E0E4EC',
                      color: 'text.primary',
                      '&:hover': { borderColor: action.color, bgcolor: `${action.color}08` },
                    }}
                  >
                    {action.label}
                  </Button>
                ))}
              </Box>
            </Paper>

            {/* Recent activity */}
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Recent Activity
              </Typography>
              {accounts && accounts.length > 0 ? (
                <Box>
                  {accounts.slice(0, 3).map((account) => (
                    <Box
                      key={account.accountId}
                      sx={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: 1.5,
                        py: 1.5,
                        borderBottom: '1px solid #F0F2F5',
                        '&:last-child': { borderBottom: 'none' },
                        cursor: 'pointer',
                        '&:hover': { bgcolor: '#F8FAFC', borderRadius: 1 },
                      }}
                      onClick={() => navigate(`/account/${account.accountId}`)}
                    >
                      <Avatar
                        sx={{
                          bgcolor: '#1A237E18',
                          width: 36,
                          height: 36,
                        }}
                      >
                        <AccountBalanceWalletIcon sx={{ color: '#1A237E', fontSize: 18 }} />
                      </Avatar>
                      <Box flex={1}>
                        <Typography variant="body2" fontWeight={500}>
                          {account.accountType} Account
                        </Typography>
                        <Typography variant="caption" color="text.secondary">
                          {formatDate(account.createdAt)}
                        </Typography>
                      </Box>
                      <Chip
                        label={account.accountStatus.replace('_', ' ')}
                        size="small"
                        sx={{ fontSize: '0.65rem', height: 20 }}
                      />
                    </Box>
                  ))}
                </Box>
              ) : (
                <Typography variant="body2" color="text.secondary" textAlign="center" py={2}>
                  No recent activity
                </Typography>
              )}
            </Paper>
          </Grid>
        </Grid>
      </Box>
    </MainLayout>
  );
};

export default DashboardPage;
