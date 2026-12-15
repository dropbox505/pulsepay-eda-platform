import apiClient from './apiClient';
import { delay } from './mockData';
import type { UserProfileResponse, UpdateProfileRequest, ChangePasswordRequest } from '../types';

const DEMO_MODE = import.meta.env.VITE_DEMO_MODE === 'true';

interface BackendUserProfile {
  id: string;
  first_name: string;
  last_name: string;
  full_name: string;
  email: string;
  phone_number: string;
  status: string;
  email_verified: boolean;
  phone_verified: boolean;
  created_at: string;
  last_login_at?: string;
}

function mapUserProfile(r: BackendUserProfile): UserProfileResponse {
  return {
    id: r.id,
    firstName: r.first_name,
    lastName: r.last_name,
    fullName: r.full_name,
    email: r.email,
    phoneNumber: r.phone_number,
    status: r.status,
    emailVerified: r.email_verified,
    phoneVerified: r.phone_verified,
    createdAt: r.created_at,
    lastLoginAt: r.last_login_at,
  };
}

const MOCK_PROFILE: UserProfileResponse = {
  id: 'usr-001',
  firstName: 'John',
  lastName: 'Doe',
  fullName: 'John Doe',
  email: 'john.doe@example.com',
  phoneNumber: '*******234',
  status: 'ACTIVE',
  emailVerified: true,
  phoneVerified: true,
  createdAt: '2024-01-15T10:30:00Z',
  lastLoginAt: new Date().toISOString(),
};

export async function getUserProfile(): Promise<UserProfileResponse> {
  if (DEMO_MODE) {
    await delay(600);
    return { ...MOCK_PROFILE };
  }
  const res = await apiClient.get<{ data: BackendUserProfile }>('/user/profile');
  return mapUserProfile(res.data.data);
}

export async function updateUserProfile(data: UpdateProfileRequest): Promise<UserProfileResponse> {
  if (DEMO_MODE) {
    await delay(800);
    return { ...MOCK_PROFILE, ...data, fullName: `${data.firstName ?? MOCK_PROFILE.firstName} ${data.lastName ?? MOCK_PROFILE.lastName}` };
  }
  const res = await apiClient.put<{ data: BackendUserProfile }>('/user/profile', data);
  return mapUserProfile(res.data.data);
}

export async function changePassword(data: ChangePasswordRequest): Promise<void> {
  if (DEMO_MODE) {
    await delay(900);
    if (data.currentPassword === 'wrong') throw new Error('Current password is incorrect');
    return;
  }
  await apiClient.post('/user/change-password', data);
}

export async function forgotPassword(email: string): Promise<void> {
  if (DEMO_MODE) {
    await delay(1000);
    return;
  }
  await apiClient.post('/user/forgot-password', { email });
}

export async function resetPassword(resetToken: string, newPassword: string, confirmPassword: string): Promise<void> {
  if (DEMO_MODE) {
    await delay(900);
    if (resetToken !== 'valid-token') throw new Error('Invalid or expired reset token');
    return;
  }
  await apiClient.post('/user/reset-password', { resetToken, newPassword, confirmPassword });
}
