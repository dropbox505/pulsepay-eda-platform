import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import { store } from '../store';
import { logout } from '../store/authSlice';
import { resolveMock, delay } from './mockData';

const DEMO_MODE = import.meta.env.VITE_DEMO_MODE === 'true';

function createCorrelationId(): string {
  if ('randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2)}`;
}

const apiClient = axios.create({
  baseURL: '/api/v1',
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

// Request interceptor: attach Bearer token + short-circuit with mock data
apiClient.interceptors.request.use(
  async (config: InternalAxiosRequestConfig) => {
    const correlationId = config.headers?.['X-Correlation-Id']
      ?? createCorrelationId();
    config.headers.set('X-Correlation-Id', correlationId);

    // Attach auth token
    const state = store.getState();
    const token = state.auth.token;
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }

    // Demo mode: intercept with a custom adapter that returns mock data
    if (DEMO_MODE) {
      const url = config.url ?? '';
      const method = config.method ?? 'get';
      const mock = resolveMock(url, method);
      if (mock !== null) {
        const [data, ms] = mock;
        config.adapter = async () => {
          await delay(ms);
          return { data, status: 200, statusText: 'OK', headers: {}, config, request: {} };
        };
      }
    }

    return config;
  },
  (error: AxiosError) => Promise.reject(error)
);

// Response interceptor: handle 401 and other HTTP errors
apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    if (error.response) {
      const status = error.response.status;
      const body = error.response.data as
        | { message?: string; error?: string; detail?: string }
        | undefined;
      const backendMessage = body?.message ?? body?.detail ?? body?.error;

      if (status === 401) {
        const wasAuthenticated = store.getState().auth.isAuthenticated;
        store.dispatch(logout());
        window.location.href = wasAuthenticated ? '/login?reason=session_expired' : '/login';
        return Promise.reject(new Error('Session expired. Please log in again.'));
      }

      if (status === 429) {
        return Promise.reject(new Error('Too many requests. Please wait a moment and try again.'));
      }

      if (status === 403) {
        return Promise.reject(new Error('You do not have permission to perform this action.'));
      }

      if (backendMessage) {
        return Promise.reject(new Error(backendMessage));
      }

      if (status >= 500) {
        return Promise.reject(new Error('A server error occurred. Please try again later.'));
      }
    }

    if (error.code === 'ECONNABORTED') {
      return Promise.reject(new Error('Request timed out. Please check your connection.'));
    }

    return Promise.reject(error);
  }
);

export default apiClient;
