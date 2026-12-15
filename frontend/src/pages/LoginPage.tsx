import React, { useState, useEffect, useRef } from 'react';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Container,
  Divider,
  IconButton,
  InputAdornment,
  Link,
  Paper,
  TextField,
  Typography,
} from '@mui/material';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import PhoneIcon from '@mui/icons-material/Phone';
import LockIcon from '@mui/icons-material/Lock';
import RefreshIcon from '@mui/icons-material/Refresh';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useNavigate, useLocation, Link as RouterLink } from 'react-router-dom';
import { loginSchema, otpSchema } from '../schemas/validationSchemas';
import { sendOtp, verifyOtp } from '../api/authApi';
import { useAuth } from '../hooks/useAuth';
import type { z } from 'zod';

type PhoneFormData = z.infer<typeof loginSchema>;
type OtpFormData = z.infer<typeof otpSchema>;

const OTP_RESEND_SECONDS = 60;

const LoginPage: React.FC = () => {
  const [step, setStep] = useState<1 | 2>(1);
  const [phone, setPhone] = useState('');
  const [timer, setTimer] = useState(0);
  const [errorMsg, setErrorMsg] = useState('');
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  const navigate = useNavigate();
  const location = useLocation();
  const { login: loginUser, isAuthenticated } = useAuth();

  const from = (location.state as { from?: { pathname: string } })?.from?.pathname ?? '/dashboard';
  const sessionExpired = new URLSearchParams(location.search).get('reason') === 'session_expired';

  useEffect(() => {
    if (isAuthenticated) navigate(from, { replace: true });
  }, [isAuthenticated, navigate, from]);

  useEffect(() => {
    return () => {
      if (timerRef.current) clearInterval(timerRef.current);
    };
  }, []);

  const startTimer = () => {
    setTimer(OTP_RESEND_SECONDS);
    timerRef.current = setInterval(() => {
      setTimer((t) => {
        if (t <= 1) {
          if (timerRef.current) clearInterval(timerRef.current);
          return 0;
        }
        return t - 1;
      });
    }, 1000);
  };

  const phoneForm = useForm<PhoneFormData>({
    resolver: zodResolver(loginSchema),
    defaultValues: { phone: '' },
  });

  const otpForm = useForm<OtpFormData>({
    resolver: zodResolver(otpSchema),
    defaultValues: { phone: '', otp: '' },
  });

  const sendOtpMutation = useMutation({
    mutationFn: (data: PhoneFormData) => sendOtp(data.phone),
    onSuccess: (_, variables) => {
      setPhone(variables.phone);
      otpForm.setValue('phone', variables.phone);
      setStep(2);
      setErrorMsg('');
      startTimer();
    },
    onError: (error: Error) => {
      setErrorMsg(error.message || 'Failed to send OTP. Please try again.');
    },
  });

  const loginMutation = useMutation({
    mutationFn: (data: OtpFormData) => verifyOtp(data.phone, data.otp),
    onSuccess: (response) => {
      loginUser(
        {
          customerId: response.customerId,
          firstName: response.firstName,
          lastName: response.lastName,
          email: response.email,
          roles: response.roles,
        },
        response.token
      );
      navigate(from, { replace: true });
    },
    onError: (error: Error) => {
      setErrorMsg(error.message || 'Invalid OTP. Please try again.');
      otpForm.setValue('otp', '');
    },
  });

  const resendOtpMutation = useMutation({
    mutationFn: () => sendOtp(phone),
    onSuccess: () => {
      setErrorMsg('');
      startTimer();
      otpForm.setValue('otp', '');
    },
    onError: (error: Error) => {
      setErrorMsg(error.message || 'Failed to resend OTP.');
    },
  });

  const onPhoneSubmit = (data: PhoneFormData) => {
    setErrorMsg('');
    sendOtpMutation.mutate(data);
  };

  const onOtpSubmit = (data: OtpFormData) => {
    setErrorMsg('');
    loginMutation.mutate(data);
  };

  return (
    <Box
      sx={{
        minHeight: '100vh',
        background: 'linear-gradient(135deg, #1A237E 0%, #0D47A1 50%, #1565C0 100%)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        p: 2,
        position: 'relative',
        overflow: 'hidden',
        '&::before': {
          content: '""',
          position: 'absolute',
          top: '-20%',
          right: '-10%',
          width: '500px',
          height: '500px',
          borderRadius: '50%',
          background: 'rgba(255,255,255,0.04)',
        },
        '&::after': {
          content: '""',
          position: 'absolute',
          bottom: '-20%',
          left: '-10%',
          width: '400px',
          height: '400px',
          borderRadius: '50%',
          background: 'rgba(255,255,255,0.04)',
        },
      }}
    >
      <Container maxWidth="xs" sx={{ position: 'relative', zIndex: 1 }}>
        {/* Logo */}
        <Box textAlign="center" mb={3}>
          <Box
            sx={{
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              width: 72,
              height: 72,
              borderRadius: '50%',
              bgcolor: 'rgba(255,255,255,0.15)',
              backdropFilter: 'blur(10px)',
              mb: 2,
            }}
          >
            <AccountBalanceIcon sx={{ fontSize: 36, color: '#fff' }} />
          </Box>
          <Typography variant="h4" fontWeight={700} color="#fff">
            EDA Banking
          </Typography>
          <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.7)', mt: 0.5 }}>
            Secure Digital Account Opening
          </Typography>
        </Box>

        <Paper
          elevation={0}
          sx={{
            p: 4,
            borderRadius: 3,
            bgcolor: '#fff',
            boxShadow: '0 20px 60px rgba(0,0,0,0.3)',
          }}
        >
          {sessionExpired && (
            <Alert severity="warning" sx={{ mb: 3, borderRadius: 2 }}>
              Your session has expired. Please sign in again.
            </Alert>
          )}

          {errorMsg && (
            <Alert severity="error" sx={{ mb: 3, borderRadius: 2 }} onClose={() => setErrorMsg('')}>
              {errorMsg}
            </Alert>
          )}

          {/* Step 1: Phone */}
          {step === 1 && (
            <Box component="form" onSubmit={phoneForm.handleSubmit(onPhoneSubmit)}>
              <Typography variant="h5" fontWeight={700} color="primary" gutterBottom>
                Welcome Back
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                Enter your registered phone number to receive a one-time passcode.
              </Typography>

              <TextField
                {...phoneForm.register('phone')}
                label="Phone Number"
                placeholder="+1234567890"
                fullWidth
                autoFocus
                autoComplete="tel"
                error={Boolean(phoneForm.formState.errors.phone)}
                helperText={phoneForm.formState.errors.phone?.message ?? 'Include country code (e.g. +1 for US)'}
                InputProps={{
                  startAdornment: (
                    <InputAdornment position="start">
                      <PhoneIcon color="action" fontSize="small" />
                    </InputAdornment>
                  ),
                }}
                sx={{ mb: 3 }}
              />

              <Button
                type="submit"
                variant="contained"
                fullWidth
                size="large"
                disabled={sendOtpMutation.isPending}
                sx={{ py: 1.5 }}
              >
                {sendOtpMutation.isPending ? (
                  <CircularProgress size={24} color="inherit" />
                ) : (
                  'Send OTP'
                )}
              </Button>

              <Divider sx={{ my: 3 }}>
                <Typography variant="caption" color="text.secondary">
                  New to EDA Banking?
                </Typography>
              </Divider>

              <Button
                variant="outlined"
                fullWidth
                component={RouterLink}
                to="/register"
                sx={{ py: 1.5, mb: 1.5 }}
              >
                Create Account
              </Button>

              <Box textAlign="center">
                <Link component={RouterLink} to="/forgot-password" variant="body2" color="text.secondary">
                  Forgot your password?
                </Link>
              </Box>
            </Box>
          )}

          {/* Step 2: OTP */}
          {step === 2 && (
            <Box component="form" onSubmit={otpForm.handleSubmit(onOtpSubmit)}>
              <Box display="flex" alignItems="center" gap={1} mb={0.5}>
                <IconButton
                  size="small"
                  onClick={() => { setStep(1); setErrorMsg(''); }}
                  sx={{ color: 'text.secondary' }}
                >
                  <ArrowBackIcon fontSize="small" />
                </IconButton>
                <Typography variant="h5" fontWeight={700} color="primary">
                  Verify OTP
                </Typography>
              </Box>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3, pl: 0.5 }}>
                A 6-digit code was sent to{' '}
                <Box component="span" fontWeight={600} color="primary.main">
                  {phone}
                </Box>
              </Typography>

              <TextField
                {...otpForm.register('otp')}
                label="6-Digit OTP"
                placeholder="000000"
                fullWidth
                autoFocus
                autoComplete="one-time-code"
                inputProps={{ maxLength: 6, style: { letterSpacing: '0.5em', textAlign: 'center', fontSize: '1.5rem' } }}
                error={Boolean(otpForm.formState.errors.otp)}
                helperText={otpForm.formState.errors.otp?.message}
                InputProps={{
                  startAdornment: (
                    <InputAdornment position="start">
                      <LockIcon color="action" fontSize="small" />
                    </InputAdornment>
                  ),
                }}
                sx={{ mb: 3 }}
              />

              <Button
                type="submit"
                variant="contained"
                fullWidth
                size="large"
                disabled={loginMutation.isPending}
                sx={{ py: 1.5, mb: 2 }}
              >
                {loginMutation.isPending ? (
                  <CircularProgress size={24} color="inherit" />
                ) : (
                  'Sign In'
                )}
              </Button>

              {/* Resend */}
              <Box textAlign="center">
                {timer > 0 ? (
                  <Typography variant="body2" color="text.secondary">
                    Resend OTP in{' '}
                    <Box component="span" fontWeight={700} color="primary.main">
                      {timer}s
                    </Box>
                  </Typography>
                ) : (
                  <Button
                    variant="text"
                    size="small"
                    startIcon={
                      resendOtpMutation.isPending ? (
                        <CircularProgress size={14} />
                      ) : (
                        <RefreshIcon fontSize="small" />
                      )
                    }
                    onClick={() => resendOtpMutation.mutate()}
                    disabled={resendOtpMutation.isPending}
                  >
                    Resend OTP
                  </Button>
                )}
              </Box>
            </Box>
          )}
        </Paper>

        {/* Footer */}
        <Box textAlign="center" mt={3}>
          <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.5)' }}>
            Protected by 256-bit SSL encryption
          </Typography>
          <Box mt={1} display="flex" justifyContent="center" gap={2}>
            <Link href="#" variant="caption" sx={{ color: 'rgba(255,255,255,0.5)', textDecoration: 'none' }}>
              Privacy Policy
            </Link>
            <Link href="#" variant="caption" sx={{ color: 'rgba(255,255,255,0.5)', textDecoration: 'none' }}>
              Terms of Service
            </Link>
          </Box>
        </Box>
      </Container>
    </Box>
  );
};

export default LoginPage;
