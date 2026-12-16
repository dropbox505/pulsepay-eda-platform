import apiClient from './apiClient';
import { MOCK_LOGIN_RESPONSE, MOCK_REGISTER_RESPONSE, delay } from './mockData';
import type { LoginResponse, RegisterData, RegisterResponse } from '../types';

const DEMO_MODE = import.meta.env.VITE_DEMO_MODE === 'true';

// Shape returned by backend AuthResponse (snake_case via @JsonProperty)
interface BackendAuthResponse {
  access_token: string;
  refresh_token: string;
  token_type: string;
  expires_in: number;
  user_id: string;
  email: string;
  full_name: string;
  roles: string[];
}

function mapAuthResponse(r: BackendAuthResponse): LoginResponse {
  const [firstName = '', ...rest] = (r.full_name ?? '').split(' ');
  return {
    token: r.access_token,
    tokenType: r.token_type ?? 'Bearer',
    expiresIn: r.expires_in,
    customerId: r.user_id,
    firstName,
    lastName: rest.join(' '),
    email: r.email,
    roles: r.roles ?? ['ROLE_CUSTOMER'],
  };
}

export async function sendOtp(phone: string): Promise<void> {
  if (DEMO_MODE) {
    await delay(700);
    console.info(`[Demo] OTP sent to ${phone} → use any 6-digit code`);
    return;
  }
  await apiClient.post('/user/send-otp', { phoneNumber: phone });
}

export async function verifyOtp(phone: string, otp: string): Promise<LoginResponse> {
  if (DEMO_MODE) {
    await delay(900);
    return { ...MOCK_LOGIN_RESPONSE };
  }
  const response = await apiClient.post<{ data: BackendAuthResponse }>('/user/verify-otp', { phoneNumber: phone, otpCode: otp });
  return mapAuthResponse(response.data.data);
}

export async function login(email: string, password: string): Promise<LoginResponse> {
  if (DEMO_MODE) {
    await delay(900);
    return { ...MOCK_LOGIN_RESPONSE };
  }
  const response = await apiClient.post<{ data: BackendAuthResponse }>('/user/login', { email, password });
  return mapAuthResponse(response.data.data);
}

export async function register(data: RegisterData): Promise<RegisterResponse> {
  if (DEMO_MODE) {
    await delay(1200);
    return { ...MOCK_REGISTER_RESPONSE };
  }
  const response = await apiClient.post<{ data: RegisterResponse }>('/user/register', {
    firstName: data.firstName,
    lastName: data.lastName,
    email: data.email,
    phoneNumber: data.phoneNumber,
    password: data.password,
  });
  return response.data.data;
}

export async function refreshToken(token: string): Promise<LoginResponse> {
  if (DEMO_MODE) {
    await delay(300);
    return { ...MOCK_LOGIN_RESPONSE };
  }
  const response = await apiClient.post<{ data: BackendAuthResponse }>('/user/refresh-token', { refreshToken: token });
  return mapAuthResponse(response.data.data);
}

export async function logoutApi(): Promise<void> {
  if (DEMO_MODE) {
    await delay(200);
    return;
  }
  await apiClient.post('/user/logout');
}

export async function logoutAll(): Promise<void> {
  if (DEMO_MODE) {
    await delay(300);
    return;
  }
  await apiClient.post('/user/logout-all');
}
