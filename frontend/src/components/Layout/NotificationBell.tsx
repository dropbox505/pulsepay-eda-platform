import React, { useState } from 'react';
import {
  Avatar,
  Badge,
  Box,
  Button,
  Chip,
  Divider,
  IconButton,
  List,
  ListItemButton,
  Popover,
  Tooltip,
  Typography,
} from '@mui/material';
import NotificationsIcon from '@mui/icons-material/Notifications';
import SwapHorizIcon from '@mui/icons-material/SwapHoriz';
import VerifiedUserIcon from '@mui/icons-material/VerifiedUser';
import SecurityIcon from '@mui/icons-material/Security';
import WarningAmberIcon from '@mui/icons-material/WarningAmber';
import InfoIcon from '@mui/icons-material/Info';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { getNotifications, markAsRead } from '../../api/notificationApi';
import { getAccountsByCustomer } from '../../api/accountApi';
import { useAuth } from '../../hooks/useAuth';

const DEMO_MODE = import.meta.env.VITE_DEMO_MODE === 'true';
import type { NotificationItem } from '../../types';

function timeAgo(dateStr: string): string {
  const diff = Date.now() - new Date(dateStr).getTime();
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  return `${Math.floor(hrs / 24)}d ago`;
}

const iconMap: Record<NotificationItem['type'], { icon: React.ReactNode; color: string }> = {
  TRANSACTION: { icon: <SwapHorizIcon sx={{ fontSize: 16 }} />, color: '#1565C0' },
  KYC: { icon: <VerifiedUserIcon sx={{ fontSize: 16 }} />, color: '#2E7D32' },
  SECURITY: { icon: <SecurityIcon sx={{ fontSize: 16 }} />, color: '#EF6C00' },
  FRAUD: { icon: <WarningAmberIcon sx={{ fontSize: 16 }} />, color: '#C62828' },
  SYSTEM: { icon: <InfoIcon sx={{ fontSize: 16 }} />, color: '#0277BD' },
};

const NotificationBell: React.FC = () => {
  const [anchorEl, setAnchorEl] = useState<HTMLElement | null>(null);
  const navigate = useNavigate();
  const qc = useQueryClient();
  const { user } = useAuth();

  const { data: accounts } = useQuery({
    queryKey: ['accounts', user?.customerId],
    queryFn: () => getAccountsByCustomer(user!.customerId),
    enabled: Boolean(user?.customerId),
    staleTime: 60_000,
  });
  const accountId = accounts?.[0]?.accountId;

  const { data: notifications } = useQuery<NotificationItem[]>({
    queryKey: ['notifications', accountId],
    queryFn: () => getNotifications(accountId),
    enabled: DEMO_MODE || Boolean(accountId),
    staleTime: 60_000,
    refetchInterval: 5 * 60_000,
  });

  const markReadMutation = useMutation({
    mutationFn: markAsRead,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const unreadCount = notifications?.filter((n) => !n.read).length ?? 0;
  const preview = notifications?.slice(0, 5) ?? [];

  return (
    <>
      <Tooltip title="Notifications">
        <IconButton onClick={(e) => setAnchorEl(e.currentTarget)} sx={{ ml: 0.5 }}>
          <Badge badgeContent={unreadCount} color="error" max={9}>
            <NotificationsIcon sx={{ color: '#1C2033' }} />
          </Badge>
        </IconButton>
      </Tooltip>

      <Popover
        open={Boolean(anchorEl)}
        anchorEl={anchorEl}
        onClose={() => setAnchorEl(null)}
        anchorOrigin={{ horizontal: 'right', vertical: 'bottom' }}
        transformOrigin={{ horizontal: 'right', vertical: 'top' }}
        PaperProps={{ elevation: 4, sx: { mt: 1, width: 360, maxHeight: 480, borderRadius: 2, overflow: 'hidden' } }}
      >
        <Box sx={{ px: 2, py: 1.5, display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <Typography variant="subtitle1" fontWeight={700}>Notifications</Typography>
          {unreadCount > 0 && (
            <Chip label={`${unreadCount} new`} color="error" size="small" />
          )}
        </Box>
        <Divider />

        {preview.length === 0 ? (
          <Box py={4} textAlign="center">
            <NotificationsIcon sx={{ fontSize: 40, color: '#B0BEC5', mb: 1 }} />
            <Typography variant="body2" color="text.secondary">No notifications</Typography>
          </Box>
        ) : (
          <List disablePadding sx={{ maxHeight: 340, overflowY: 'auto' }}>
            {preview.map((notif) => {
              const { icon, color } = iconMap[notif.type] ?? iconMap.SYSTEM;
              return (
                <ListItemButton
                  key={notif.id}
                  onClick={() => {
                    if (!notif.read) markReadMutation.mutate(notif.id);
                    setAnchorEl(null);
                    navigate('/notifications');
                  }}
                  sx={{
                    px: 2,
                    py: 1.5,
                    gap: 1.5,
                    bgcolor: notif.read ? 'transparent' : 'rgba(26,35,126,0.04)',
                    borderLeft: notif.read ? '3px solid transparent' : '3px solid #1A237E',
                    '&:hover': { bgcolor: '#F8FAFC' },
                  }}
                >
                  <Avatar sx={{ bgcolor: `${color}18`, width: 36, height: 36, flexShrink: 0 }}>
                    <Box sx={{ color }}>{icon}</Box>
                  </Avatar>
                  <Box flex={1} minWidth={0}>
                    <Box display="flex" justifyContent="space-between">
                      <Typography variant="body2" fontWeight={notif.read ? 400 : 600} noWrap sx={{ maxWidth: 200 }}>
                        {notif.title}
                      </Typography>
                      <Typography variant="caption" color="text.secondary" whiteSpace="nowrap" ml={1}>
                        {timeAgo(notif.createdAt)}
                      </Typography>
                    </Box>
                    <Typography variant="caption" color="text.secondary" sx={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
                      {notif.message}
                    </Typography>
                  </Box>
                </ListItemButton>
              );
            })}
          </List>
        )}

        <Divider />
        <Box p={1.5} textAlign="center">
          <Button
            size="small"
            onClick={() => { setAnchorEl(null); navigate('/notifications'); }}
          >
            View All Notifications
          </Button>
        </Box>
      </Popover>
    </>
  );
};

export default NotificationBell;
