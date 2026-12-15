import React, { useState } from 'react';
import {
  Alert,
  Box,
  Card,
  CardContent,
  Divider,
  Grid,
  Paper,
  Skeleton,
  Typography,
} from '@mui/material';
import TrendingUpIcon from '@mui/icons-material/TrendingUp';
import AccountBalanceWalletIcon from '@mui/icons-material/AccountBalanceWallet';
import VerifiedUserIcon from '@mui/icons-material/VerifiedUser';
import GppBadIcon from '@mui/icons-material/GppBad';
import {
  LineChart,
  Line,
  BarChart,
  Bar,
  PieChart,
  Pie,
  Cell,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
} from 'recharts';
import { useQuery } from '@tanstack/react-query';
import { getDashboardSummary, getAnalyticsRange } from '../api/analyticsApi';
import MainLayout from '../components/Layout/MainLayout';
import type { DashboardSummary, DailyAnalytics } from '../types';

interface StatCardProps {
  title: string;
  value: string | number;
  subtitle: string;
  icon: React.ReactNode;
  color: string;
  trend?: string;
}

const StatCard: React.FC<StatCardProps> = ({ title, value, subtitle, icon, color, trend }) => (
  <Card sx={{ height: '100%' }}>
    <CardContent sx={{ p: 3 }}>
      <Box display="flex" alignItems="flex-start" justifyContent="space-between">
        <Box>
          <Typography variant="caption" color="text.secondary" sx={{ textTransform: 'uppercase', letterSpacing: '0.08em', fontWeight: 600 }}>
            {title}
          </Typography>
          <Typography variant="h4" fontWeight={700} color="text.primary" sx={{ mt: 0.5, mb: 0.25 }}>
            {value}
          </Typography>
          <Typography variant="caption" color="text.secondary">
            {subtitle}
          </Typography>
          {trend && (
            <Box display="flex" alignItems="center" gap={0.5} mt={0.5}>
              <TrendingUpIcon sx={{ fontSize: 14, color: 'success.main' }} />
              <Typography variant="caption" color="success.main" fontWeight={600}>
                {trend}
              </Typography>
            </Box>
          )}
        </Box>
        <Box
          sx={{
            width: 48,
            height: 48,
            borderRadius: 2,
            bgcolor: `${color}18`,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color,
          }}
        >
          {icon}
        </Box>
      </Box>
    </CardContent>
  </Card>
);

const COLORS = ['#2E7D32', '#C62828', '#EF6C00', '#1A237E'];

const AnalyticsPage: React.FC = () => {
  const today = new Date().toISOString().split('T')[0];
  const sevenDaysAgo = new Date(Date.now() - 7 * 24 * 60 * 60 * 1000).toISOString().split('T')[0];
  const [startDate] = useState(sevenDaysAgo);
  const [endDate] = useState(today);

  const { data: summary, isLoading: summaryLoading, error: summaryError } = useQuery<DashboardSummary>({
    queryKey: ['dashboardSummary'],
    queryFn: getDashboardSummary,
    staleTime: 60_000,
    refetchInterval: 120_000,
  });

  const { data: dailyAnalytics, isLoading: dailyLoading } = useQuery<DailyAnalytics>({
    queryKey: ['dailyAnalytics', startDate, endDate],
    queryFn: () => getAnalyticsRange(startDate, endDate),
    staleTime: 60_000,
  });

  const kycDonutData = summary
    ? [
        { name: 'Approved', value: summary.kycMetrics.approved },
        { name: 'Rejected', value: summary.kycMetrics.rejected },
        { name: 'Pending', value: summary.kycMetrics.pending },
      ]
    : [];

  const fraudBarData = dailyAnalytics?.entries.map((e) => ({
    date: e.date.slice(5), // MM-DD
    opened: e.accountsOpened,
    approved: e.kycApproved,
    rejected: e.kycRejected,
    fraud: e.fraudFlagged,
  })) ?? [];

  if (summaryError) {
    return (
      <MainLayout>
        <Alert severity="error" sx={{ borderRadius: 2 }}>
          Failed to load analytics data. You may not have permission to view this page.
        </Alert>
      </MainLayout>
    );
  }

  return (
    <MainLayout>
      <Box>
        <Box mb={3}>
          <Typography variant="h4" fontWeight={700} color="primary" gutterBottom>
            Analytics Dashboard
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Real-time insights for account opening and KYC operations
          </Typography>
        </Box>

        {/* Summary Stats */}
        <Grid container spacing={2.5} sx={{ mb: 4 }}>
          {summaryLoading
            ? [1, 2, 3, 4].map((n) => (
                <Grid item xs={12} sm={6} lg={3} key={n}>
                  <Skeleton variant="rounded" height={130} sx={{ borderRadius: 2 }} />
                </Grid>
              ))
            : summary && (
                <>
                  <Grid item xs={12} sm={6} lg={3}>
                    <StatCard
                      title="Total Accounts"
                      value={summary.accountMetrics.totalAccounts.toLocaleString()}
                      subtitle="All time registrations"
                      icon={<AccountBalanceWalletIcon />}
                      color="#1A237E"
                      trend="+12% this week"
                    />
                  </Grid>
                  <Grid item xs={12} sm={6} lg={3}>
                    <StatCard
                      title="Approval Rate"
                      value={`${summary.kycMetrics.approvalRate.toFixed(1)}%`}
                      subtitle={`${summary.kycMetrics.approved} approved`}
                      icon={<VerifiedUserIcon />}
                      color="#2E7D32"
                    />
                  </Grid>
                  <Grid item xs={12} sm={6} lg={3}>
                    <StatCard
                      title="KYC Pending"
                      value={summary.kycMetrics.pending.toLocaleString()}
                      subtitle="Awaiting decision"
                      icon={<TrendingUpIcon />}
                      color="#EF6C00"
                    />
                  </Grid>
                  <Grid item xs={12} sm={6} lg={3}>
                    <StatCard
                      title="Fraud Rate"
                      value={`${summary.fraudMetrics.fraudRate.toFixed(2)}%`}
                      subtitle={`${summary.fraudMetrics.flaggedTransactions} flagged`}
                      icon={<GppBadIcon />}
                      color="#C62828"
                    />
                  </Grid>
                </>
              )}
        </Grid>

        <Grid container spacing={3}>
          {/* Daily Accounts Line Chart */}
          <Grid item xs={12} lg={8}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Daily Account Activity (Last 7 Days)
              </Typography>
              <Divider sx={{ mb: 3 }} />
              {dailyLoading ? (
                <Skeleton variant="rounded" height={280} />
              ) : (
                <ResponsiveContainer width="100%" height={280}>
                  <LineChart data={fraudBarData} margin={{ top: 5, right: 20, bottom: 5, left: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#F0F2F5" />
                    <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip
                      contentStyle={{
                        borderRadius: 8,
                        border: '1px solid #E8EBF0',
                        boxShadow: '0 4px 16px rgba(0,0,0,0.1)',
                      }}
                    />
                    <Legend wrapperStyle={{ fontSize: 12 }} />
                    <Line
                      type="monotone"
                      dataKey="opened"
                      name="Accounts Opened"
                      stroke="#1A237E"
                      strokeWidth={2.5}
                      dot={{ r: 4, fill: '#1A237E' }}
                      activeDot={{ r: 6 }}
                    />
                    <Line
                      type="monotone"
                      dataKey="approved"
                      name="KYC Approved"
                      stroke="#2E7D32"
                      strokeWidth={2.5}
                      dot={{ r: 4, fill: '#2E7D32' }}
                    />
                    <Line
                      type="monotone"
                      dataKey="rejected"
                      name="KYC Rejected"
                      stroke="#C62828"
                      strokeWidth={2}
                      dot={{ r: 3, fill: '#C62828' }}
                      strokeDasharray="4 4"
                    />
                  </LineChart>
                </ResponsiveContainer>
              )}
            </Paper>
          </Grid>

          {/* KYC Donut */}
          <Grid item xs={12} sm={6} lg={4}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                KYC Outcome Breakdown
              </Typography>
              <Divider sx={{ mb: 3 }} />
              {summaryLoading ? (
                <Skeleton variant="circular" width={240} height={240} sx={{ mx: 'auto' }} />
              ) : kycDonutData.some((d) => d.value > 0) ? (
                <ResponsiveContainer width="100%" height={260}>
                  <PieChart>
                    <Pie
                      data={kycDonutData}
                      cx="50%"
                      cy="50%"
                      innerRadius={70}
                      outerRadius={110}
                      paddingAngle={3}
                      dataKey="value"
                      label={({ name, percent }) =>
                        `${name}: ${(percent * 100).toFixed(0)}%`
                      }
                      labelLine={false}
                    >
                      {kycDonutData.map((_, index) => (
                        <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip
                      contentStyle={{
                        borderRadius: 8,
                        border: '1px solid #E8EBF0',
                        boxShadow: '0 4px 16px rgba(0,0,0,0.1)',
                      }}
                    />
                    <Legend
                      wrapperStyle={{ fontSize: 12 }}
                      formatter={(value, entry) => (
                        <span style={{ color: '#1C2033' }}>
                          {value}: {(entry.payload as { value: number }).value}
                        </span>
                      )}
                    />
                  </PieChart>
                </ResponsiveContainer>
              ) : (
                <Box textAlign="center" py={6}>
                  <Typography variant="body2" color="text.secondary">
                    No KYC data available
                  </Typography>
                </Box>
              )}
            </Paper>
          </Grid>

          {/* Fraud Detection Bar Chart */}
          <Grid item xs={12}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Fraud Detection Activity
              </Typography>
              <Divider sx={{ mb: 3 }} />
              {dailyLoading ? (
                <Skeleton variant="rounded" height={240} />
              ) : (
                <ResponsiveContainer width="100%" height={240}>
                  <BarChart data={fraudBarData} margin={{ top: 5, right: 20, bottom: 5, left: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#F0F2F5" />
                    <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip
                      contentStyle={{
                        borderRadius: 8,
                        border: '1px solid #E8EBF0',
                        boxShadow: '0 4px 16px rgba(0,0,0,0.1)',
                      }}
                    />
                    <Legend wrapperStyle={{ fontSize: 12 }} />
                    <Bar dataKey="opened" name="Accounts Opened" fill="#1A237E" radius={[4, 4, 0, 0]} />
                    <Bar dataKey="fraud" name="Fraud Flagged" fill="#C62828" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              )}
            </Paper>
          </Grid>
        </Grid>
      </Box>
    </MainLayout>
  );
};

export default AnalyticsPage;
