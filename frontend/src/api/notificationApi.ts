import apiClient from './apiClient';
import { delay } from './mockData';
import type { NotificationItem } from '../types';

const DEMO_MODE = import.meta.env.VITE_DEMO_MODE === 'true';

// Backend notification shape (delivery-focused: EMAIL/SMS channels)
interface BackendNotification {
  notificationId: string;
  notificationType?: 'EMAIL' | 'SMS' | 'PUSH';
  accountId?: string;
  type?: string;
  channel?: string;
  recipient?: string;
  subject?: string;
  message?: string;
  status?: string;
  retryCount?: number;
  createdAt?: string;
  sentAt?: string;
  failureReason?: string;
  read?: boolean;
  readAt?: string;
}

function mapNotification(r: BackendNotification): NotificationItem {
  const normalizedStatus = r.status?.toUpperCase();
  const read = normalizedStatus === 'DELIVERED' || normalizedStatus === 'SENT';
  return {
    id: r.notificationId,
    type: 'SYSTEM',
    title: r.subject ?? (r.message ? r.message.substring(0, 60) : 'Notification'),
    message: r.message ?? '',
    // Backend tracks delivery status, not read status — treat SENT/DELIVERED as read
    read: r.read ?? read,
    createdAt: r.createdAt ?? r.sentAt ?? new Date().toISOString(),
    icon: r.notificationType?.toLowerCase() ?? 'system',
    status: normalizedStatus as NotificationItem['status'],
    channel: r.notificationType,
    retryCount: r.retryCount,
    failureReason: r.failureReason,
  };
}

const MOCK_NOTIFICATIONS: NotificationItem[] = [
  {
    id: 'notif-001',
    type: 'TRANSACTION',
    title: 'Transaction Completed',
    message: 'Your transfer of $500.00 to ACC-9876 was completed successfully.',
    read: false,
    createdAt: new Date(Date.now() - 5 * 60 * 1000).toISOString(),
    icon: 'transaction',
  },
  {
    id: 'notif-002',
    type: 'KYC',
    title: 'KYC Approved',
    message: 'Your identity verification has been approved. Your account is now fully active.',
    read: false,
    createdAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    icon: 'kyc',
  },
  {
    id: 'notif-003',
    type: 'SECURITY',
    title: 'New Login Detected',
    message: 'A new login was detected from Chrome on Windows. If this was not you, please secure your account.',
    read: true,
    createdAt: new Date(Date.now() - 24 * 60 * 60 * 1000).toISOString(),
    icon: 'security',
  },
  {
    id: 'notif-004',
    type: 'TRANSACTION',
    title: 'Deposit Received',
    message: 'A deposit of $1,200.00 has been credited to your SAVINGS account.',
    read: true,
    createdAt: new Date(Date.now() - 2 * 24 * 60 * 60 * 1000).toISOString(),
    icon: 'transaction',
  },
  {
    id: 'notif-005',
    type: 'SYSTEM',
    title: 'Profile Updated',
    message: 'Your profile information was updated successfully.',
    read: true,
    createdAt: new Date(Date.now() - 3 * 24 * 60 * 60 * 1000).toISOString(),
    icon: 'system',
  },
  {
    id: 'notif-006',
    type: 'FRAUD',
    title: 'Fraud Alert Resolved',
    message: 'A potential fraud alert on your account has been reviewed and cleared.',
    read: true,
    createdAt: new Date(Date.now() - 5 * 24 * 60 * 60 * 1000).toISOString(),
    icon: 'fraud',
  },
];

let notifications = [...MOCK_NOTIFICATIONS];
const locallyReadNotificationIds = new Set<string>();
let backendNotificationCache: NotificationItem[] = [];

export async function getNotifications(accountId?: string): Promise<NotificationItem[]> {
  if (DEMO_MODE) {
    await delay(500);
    return [...notifications];
  }
  if (!accountId) return [];
  const res = await apiClient.get<BackendNotification[]>(`/notifications/${accountId}`);
  backendNotificationCache = res.data.map((notification) => {
    const item = mapNotification(notification);
    return locallyReadNotificationIds.has(item.id)
      ? { ...item, read: true }
      : item;
  });
  return backendNotificationCache;
}

export async function getUnreadCount(accountId?: string): Promise<number> {
  if (DEMO_MODE) {
    await delay(200);
    return notifications.filter((n) => !n.read).length;
  }
  const items = await getNotifications(accountId);
  return items.filter((n) => !n.read).length;
}

export async function markAsRead(id: string): Promise<void> {
  if (DEMO_MODE) {
    await delay(300);
    notifications = notifications.map((n) => n.id === id ? { ...n, read: true } : n);
    return;
  }
  await apiClient.post(`/notifications/${id}/read`);
  locallyReadNotificationIds.add(id);
  backendNotificationCache = backendNotificationCache.map((notification) =>
    notification.id === id ? { ...notification, read: true } : notification
  );
}

export async function markAllAsRead(accountId?: string): Promise<void> {
  if (DEMO_MODE) {
    await delay(400);
    notifications = notifications.map((n) => {
      locallyReadNotificationIds.add(n.id);
      return { ...n, read: true };
    });
    backendNotificationCache = backendNotificationCache.map((n) => {
      locallyReadNotificationIds.add(n.id);
      return { ...n, read: true };
    });
    return;
  }
  if (accountId) {
    await apiClient.post(`/notifications/account/${accountId}/read-all`);
  }
  notifications = notifications.map((n) => ({ ...n, read: true }));
}

export async function retryNotification(notificationId: string): Promise<NotificationItem> {
  if (DEMO_MODE) {
    await delay(500);
    notifications = notifications.map((n) =>
      n.id === notificationId
        ? { ...n, status: 'SENT', retryCount: (n.retryCount ?? 0) + 1, read: true }
        : n
    );
    return notifications.find((n) => n.id === notificationId)!;
  }
  const res = await apiClient.post<BackendNotification>(`/notifications/retry/${notificationId}`);
  return mapNotification(res.data);
}
