import React, { Suspense, lazy } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { CssBaseline, ThemeProvider } from '@mui/material';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Provider } from 'react-redux';
import { store } from './store';
import theme from './theme';
import ProtectedRoute from './components/Auth/ProtectedRoute';
import ErrorBoundary from './components/Common/ErrorBoundary';
import LoadingSpinner from './components/Common/LoadingSpinner';

// Lazy-loaded pages for code splitting
const LoginPage = lazy(() => import('./pages/LoginPage'));
const RegisterPage = lazy(() => import('./pages/RegisterPage'));
const OtpPage = lazy(() => import('./pages/OtpPage'));
const DashboardPage = lazy(() => import('./pages/DashboardPage'));
const OpenAccountPage = lazy(() => import('./pages/OpenAccountPage'));
const AccountDetailPage = lazy(() => import('./pages/AccountDetailPage'));
const KycStatusPage = lazy(() => import('./pages/KycStatusPage'));
const AnalyticsPage = lazy(() => import('./pages/AnalyticsPage'));
const AuditTrailPage = lazy(() => import('./pages/AuditTrailPage'));
const TransactionHistoryPage = lazy(() => import('./pages/TransactionHistoryPage'));
const NewTransactionPage = lazy(() => import('./pages/NewTransactionPage'));
const BulkTransferPage = lazy(() => import('./pages/BulkTransferPage'));
const TransactionDetailPage = lazy(() => import('./pages/TransactionDetailPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const SecuritySettingsPage = lazy(() => import('./pages/SecuritySettingsPage'));
const ForgotPasswordPage = lazy(() => import('./pages/ForgotPasswordPage'));
const ResetPasswordPage = lazy(() => import('./pages/ResetPasswordPage'));
const NotificationsPage = lazy(() => import('./pages/NotificationsPage'));
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 2,
      staleTime: 30_000,
      gcTime: 5 * 60_000,
      refetchOnWindowFocus: false,
    },
    mutations: {
      retry: 0,
    },
  },
});

function AppRoutes() {
  return (
    <Suspense fallback={<LoadingSpinner message="Loading…" fullScreen />}>
      <Routes>
        {/* Public routes */}
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/otp" element={<OtpPage />} />

        {/* Protected routes */}
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <DashboardPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/account/open"
          element={
            <ProtectedRoute>
              <OpenAccountPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/account/:accountId"
          element={
            <ProtectedRoute>
              <AccountDetailPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/kyc/:accountId"
          element={
            <ProtectedRoute>
              <KycStatusPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/analytics"
          element={
            <ProtectedRoute requiredRole="ROLE_ADMIN">
              <AnalyticsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/audit/:accountId"
          element={
            <ProtectedRoute>
              <AuditTrailPage />
            </ProtectedRoute>
          }
        />
        {/* Also allow /audit without an accountId — just show layout with guidance */}
        <Route
          path="/audit"
          element={
            <ProtectedRoute>
              <Navigate to="/dashboard" replace />
            </ProtectedRoute>
          }
        />

        {/* Transaction routes */}
        <Route
          path="/transactions"
          element={
            <ProtectedRoute>
              <TransactionHistoryPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/transactions/new"
          element={
            <ProtectedRoute>
              <NewTransactionPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/transactions/bulk"
          element={
            <ProtectedRoute>
              <BulkTransferPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/transactions/:transactionId"
          element={
            <ProtectedRoute>
              <TransactionDetailPage />
            </ProtectedRoute>
          }
        />

        {/* Profile & Settings routes */}
        <Route
          path="/profile"
          element={
            <ProtectedRoute>
              <ProfilePage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/settings/security"
          element={
            <ProtectedRoute>
              <SecuritySettingsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/notifications"
          element={
            <ProtectedRoute>
              <NotificationsPage />
            </ProtectedRoute>
          }
        />

        {/* Public auth routes */}
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />

        {/* Default redirect */}
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  );
}

function App() {
  return (
    <ErrorBoundary>
      <Provider store={store}>
        <QueryClientProvider client={queryClient}>
          <ThemeProvider theme={theme}>
            <CssBaseline />
            <BrowserRouter>
              <AppRoutes />
            </BrowserRouter>
          </ThemeProvider>
        </QueryClientProvider>
      </Provider>
    </ErrorBoundary>
  );
}

export default App;
