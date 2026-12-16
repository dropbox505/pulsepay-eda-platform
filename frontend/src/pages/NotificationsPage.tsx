import React, { useState } from 'react';
import {
  Avatar,
  Badge,
  Box,
  Button,
  Chip,
  Paper,
  Skeleton,
  Typography,
} from '@mui/material';
import NotificationsIcon from '@mui/icons-material/Notifications';
import SwapHorizIcon from '@mui/icons-material/SwapHoriz';
import VerifiedUserIcon from '@mui/icons-material/VerifiedUser';
import SecurityIcon from '@mui/icons-material/Security';
import WarningAmberIcon from '@mui/icons-material/WarningAmber';
import InfoIcon from '@mui/icons-material/Info';
import DoneAllIcon from '@mui/icons-material/DoneAll';
import RefreshIcon from '@mui/icons-material/Refresh';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import MainLayout from '../components/Layout/MainLayout';
import { getNotifications, markAsRead, markAllAsRead, retryNotification } from '../api/notificationApi';
import { getAccountsByCustomer } from '../api/accountApi';
import { useAuth } from '../hooks/useAuth';
import type { AccountResponse, NotificationItem } from '../types';

const DEMO_MODE = import.meta.env.VITE_DEMO_MODE === 'true';

function timeAgo(dateStr: string): string {
  const diff = Date.now() - new Date(dateStr).getTime();
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  return `${days}d ago`;
}

const NotifIcon: React.FC<{ type: NotificationItem['type'] }> = ({ type }) => {
  const map: Record<NotificationItem['type'], { icon: React.ReactNode; color: string }> = {
    TRANSACTION: { icon: <SwapHorizIcon sx={{ fontSize: 20 }} />, color: '#1565C0' },
    KYC: { icon: <VerifiedUserIcon sx={{ fontSize: 20 }} />, color: '#2E7D32' },
    SECURITY: { icon: <SecurityIcon sx={{ fontSize: 20 }} />, color: '#EF6C00' },
    FRAUD: { icon: <WarningAmberIcon sx={{ fontSize: 20 }} />, color: '#C62828' },
    SYSTEM: { icon: <InfoIcon sx={{ fontSize: 20 }} />, color: '#0277BD' },
  };
  const { icon, color } = map[type] ?? map.SYSTEM;
  return (
    <Avatar sx={{ bgcolor: `${color}18`, width: 44, height: 44 }}>
      <Box sx={{ color }}>{icon}</Box>
    </Avatar>
  );
};

const NotificationsPage: React.FC = () => {
  const [filter, setFilter] = useState<'all' | 'unread'>('all');
  const qc = useQueryClient();
  const { user } = useAuth();

  const { data: accounts } = useQuery<AccountResponse[]>({
    queryKey: ['accounts', user?.customerId],
    queryFn: () => getAccountsByCustomer(user!.customerId),
    enabled: Boolean(user?.customerId) && !DEMO_MODE,
    staleTime: 60_000,
  });

  const accountId = accounts?.[0]?.accountId;

  const { data: notifications, isLoading } = useQuery<NotificationItem[]>({
    queryKey: ['notifications', accountId],
    queryFn: () => getNotifications(accountId),
    enabled: DEMO_MODE || Boolean(accountId),
    staleTime: 30_000,
  });

  const markReadMutation = useMutation({
    mutationFn: markAsRead,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const markAllMutation = useMutation({
    mutationFn: () => markAllAsRead(accountId),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const retryMutation = useMutation({
    mutationFn: retryNotification,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const unreadCount = notifications?.filter((n) => !n.read).length ?? 0;
  const displayed = filter === 'unread' ? notifications?.filter((n) => !n.read) : notifications;

  return (
    <MainLayout>
      <Box maxWidth={800} mx="auto">
        <Box display="flex" justifyContent="space-between" alignItems="center" mb={3}>
          <Box display="flex" alignItems="center" gap={1.5}>
            <Badge badgeContent={unreadCount} color="error">
              <NotificationsIcon color="primary" sx={{ fontSize: 28 }} />
            </Badge>
            <Box>
              <Typography variant="h5" fontWeight={700}>Notifications</Typography>
              <Typography variant="body2" color="text.secondary">
                {unreadCount > 0 ? `${unreadCount} unread message${unreadCount > 1 ? 's' : ''}` : 'All caught up!'}
              </Typography>
            </Box>
          </Box>
          {unreadCount > 0 && (
            <Button
              startIcon={<DoneAllIcon />}
              variant="outlined"
              size="small"
              onClick={() => markAllMutation.mutate()}
              disabled={markAllMutation.isPending}
            >
              Mark All Read
            </Button>
          )}
        </Box>

        {/* Filter tabs */}
        <Box display="flex" gap={1} mb={2.5}>
          {(['all', 'unread'] as const).map((f) => (
            <Chip
              key={f}
              label={f === 'all' ? `All (${notifications?.length ?? 0})` : `Unread (${unreadCount})`}
              onClick={() => setFilter(f)}
              color={filter === f ? 'primary' : 'default'}
              variant={filter === f ? 'filled' : 'outlined'}
              sx={{ textTransform: 'capitalize' }}
            />
          ))}
        </Box>

        <Paper elevation={1} sx={{ borderRadius: 3, overflow: 'hidden' }}>
          {isLoading ? (
            [1, 2, 3, 4].map((n) => (
              <Box key={n} sx={{ px: 3, py: 2, borderBottom: '1px solid #F0F2F5' }}>
                <Box display="flex" gap={2} alignItems="flex-start">
                  <Skeleton variant="circular" width={44} height={44} />
                  <Box flex={1}>
                    <Skeleton width="40%" height={20} sx={{ mb: 0.5 }} />
                    <Skeleton width="80%" height={16} />
                  </Box>
                </Box>
              </Box>
            ))
          ) : displayed && displayed.length > 0 ? (
            displayed.map((notif, idx) => (
              <Box
                key={notif.id}
                onClick={() => !notif.read && markReadMutation.mutate(notif.id)}
                sx={{
                  px: 3,
                  py: 2.5,
                  display: 'flex',
                  gap: 2,
                  alignItems: 'flex-start',
                  bgcolor: notif.read ? 'transparent' : 'rgba(26,35,126,0.03)',
                  borderLeft: notif.read ? 'none' : '3px solid #1A237E',
                  borderBottom: idx < displayed.length - 1 ? '1px solid #F0F2F5' : 'none',
                  cursor: notif.read ? 'default' : 'pointer',
                  transition: 'background-color 0.15s',
                  '&:hover': { bgcolor: '#F8FAFC' },
                }}
              >
                <NotifIcon type={notif.type} />
                <Box flex={1} minWidth={0}>
                  <Box display="flex" justifyContent="space-between" alignItems="flex-start">
                    <Typography variant="body2" fontWeight={notif.read ? 400 : 600} sx={{ pr: 1 }}>
                      {notif.title}
                    </Typography>
                    <Typography variant="caption" color="text.secondary" whiteSpace="nowrap">
                      {timeAgo(notif.createdAt)}
                    </Typography>
                  </Box>
                  <Typography variant="body2" color="text.secondary" sx={{ mt: 0.25, lineHeight: 1.5 }}>
                    {notif.message}
                  </Typography>
                  <Box display="flex" gap={1} mt={1}>
                    <Chip
                      label={notif.type}
                      size="small"
                      variant="outlined"
                      sx={{ fontSize: '0.65rem', height: 20 }}
                    />
                    {!notif.read && (
                      <Chip label="New" size="small" color="primary" sx={{ fontSize: '0.65rem', height: 20 }} />
                    )}
                    {notif.status && (
                      <Chip
                        label={notif.status}
                        size="small"
                        color={notif.status === 'FAILED' ? 'error' : notif.status === 'SENT' || notif.status === 'DELIVERED' ? 'success' : 'warning'}
                        variant="outlined"
                        sx={{ fontSize: '0.65rem', height: 20 }}
                      />
                    )}
                    {typeof notif.retryCount === 'number' && notif.retryCount > 0 && (
                      <Chip
                        label={`${notif.retryCount} retry${notif.retryCount === 1 ? '' : 'ies'}`}
                        size="small"
                        variant="outlined"
                        sx={{ fontSize: '0.65rem', height: 20 }}
                      />
                    )}
                    {notif.status === 'FAILED' && (
                      <Button
                        size="small"
                        startIcon={<RefreshIcon />}
                        onClick={(event) => {
                          event.stopPropagation();
                          retryMutation.mutate(notif.id);
                        }}
                        disabled={retryMutation.isPending}
                        sx={{ ml: 'auto', minHeight: 24 }}
                      >
                        Retry
                      </Button>
                    )}
                  </Box>
                </Box>
              </Box>
            ))
          ) : (
            <Box py={8} textAlign="center">
              <NotificationsIcon sx={{ fontSize: 56, color: '#B0BEC5', mb: 2 }} />
              <Typography variant="h6" color="text.secondary" gutterBottom>
                {filter === 'unread' ? 'No unread notifications' : 'No notifications yet'}
              </Typography>
              <Typography variant="body2" color="text.secondary">
                You're all caught up!
              </Typography>
            </Box>
          )}
        </Paper>
      </Box>
    </MainLayout>
  );
};

export default NotificationsPage;
