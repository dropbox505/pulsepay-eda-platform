import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Container,
  IconButton,
  InputAdornment,
  Paper,
  TextField,
  Typography,
} from '@mui/material';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import LockIcon from '@mui/icons-material/Lock';
import VisibilityIcon from '@mui/icons-material/Visibility';
import VisibilityOffIcon from '@mui/icons-material/VisibilityOff';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useMutation } from '@tanstack/react-query';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { resetPassword } from '../api/userApi';

const schema = z
  .object({
    newPassword: z
      .string()
      .min(8, 'Must be at least 8 characters')
      .regex(/[A-Z]/, 'Must contain an uppercase letter')
      .regex(/[a-z]/, 'Must contain a lowercase letter')
      .regex(/\d/, 'Must contain a number')
      .regex(/[@$!%*?&]/, 'Must contain a special character'),
    confirmPassword: z.string().min(1, 'Please confirm your password'),
  })
  .refine((d) => d.newPassword === d.confirmPassword, {
    message: 'Passwords do not match',
    path: ['confirmPassword'],
  });

type FormData = z.infer<typeof schema>;

const ResetPasswordPage: React.FC = () => {
  const [showNew, setShowNew] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [done, setDone] = useState(false);
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') ?? '';

  const { register, handleSubmit, formState: { errors } } = useForm<FormData>({
    resolver: zodResolver(schema),
  });

  const mutation = useMutation({
    mutationFn: (data: FormData) =>
      resetPassword(token || 'valid-token', data.newPassword, data.confirmPassword),
    onSuccess: () => setDone(true),
  });

  if (!token && import.meta.env.PROD) {
    return (
      <Box minHeight="100vh" display="flex" alignItems="center" justifyContent="center" bgcolor="#f4f6f9">
        <Alert severity="error" sx={{ maxWidth: 400 }}>
          Invalid or missing reset token. Please request a new password reset link.
        </Alert>
      </Box>
    );
  }

  return (
    <Box
      sx={{
        minHeight: '100vh',
        background: 'linear-gradient(135deg, #1A237E 0%, #0D47A1 50%, #1565C0 100%)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        p: 2,
      }}
    >
      <Container maxWidth="xs" sx={{ position: 'relative', zIndex: 1 }}>
        <Box textAlign="center" mb={3}>
          <Box
            sx={{
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              width: 72, height: 72,
              borderRadius: '50%',
              bgcolor: 'rgba(255,255,255,0.15)',
              backdropFilter: 'blur(10px)',
              mb: 2,
            }}
          >
            <AccountBalanceIcon sx={{ fontSize: 36, color: '#fff' }} />
          </Box>
          <Typography variant="h4" fontWeight={700} color="#fff">PulsePay</Typography>
        </Box>

        <Paper elevation={0} sx={{ p: 4, borderRadius: 3, bgcolor: '#fff', boxShadow: '0 20px 60px rgba(0,0,0,0.3)' }}>
          {!done ? (
            <>
              <Typography variant="h5" fontWeight={700} color="primary" gutterBottom>
                Set New Password
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                Choose a strong password for your account.
              </Typography>

              {mutation.isError && (
                <Alert severity="error" sx={{ mb: 3, borderRadius: 2 }}>
                  {(mutation.error as Error).message}
                </Alert>
              )}

              <Box component="form" onSubmit={handleSubmit((d) => mutation.mutate(d))}>
                <TextField
                  {...register('newPassword')}
                  label="New Password"
                  type={showNew ? 'text' : 'password'}
                  fullWidth
                  autoFocus
                  error={Boolean(errors.newPassword)}
                  helperText={errors.newPassword?.message}
                  InputProps={{
                    startAdornment: <InputAdornment position="start"><LockIcon color="action" fontSize="small" /></InputAdornment>,
                    endAdornment: (
                      <InputAdornment position="end">
                        <IconButton size="small" onClick={() => setShowNew(!showNew)}>
                          {showNew ? <VisibilityOffIcon fontSize="small" /> : <VisibilityIcon fontSize="small" />}
                        </IconButton>
                      </InputAdornment>
                    ),
                  }}
                  sx={{ mb: 2.5 }}
                />
                <TextField
                  {...register('confirmPassword')}
                  label="Confirm New Password"
                  type={showConfirm ? 'text' : 'password'}
                  fullWidth
                  error={Boolean(errors.confirmPassword)}
                  helperText={errors.confirmPassword?.message}
                  InputProps={{
                    startAdornment: <InputAdornment position="start"><LockIcon color="action" fontSize="small" /></InputAdornment>,
                    endAdornment: (
                      <InputAdornment position="end">
                        <IconButton size="small" onClick={() => setShowConfirm(!showConfirm)}>
                          {showConfirm ? <VisibilityOffIcon fontSize="small" /> : <VisibilityIcon fontSize="small" />}
                        </IconButton>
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
                  disabled={mutation.isPending}
                  sx={{ py: 1.5 }}
                >
                  {mutation.isPending ? <CircularProgress size={24} color="inherit" /> : 'Reset Password'}
                </Button>
              </Box>
            </>
          ) : (
            <Box textAlign="center">
              <Box sx={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: 72, height: 72, borderRadius: '50%', bgcolor: '#E8F5E9', mb: 2 }}>
                <CheckCircleIcon sx={{ fontSize: 40, color: '#4CAF50' }} />
              </Box>
              <Typography variant="h5" fontWeight={700} color="primary" gutterBottom>Password Reset!</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                Your password has been updated successfully. Please sign in with your new password.
              </Typography>
              <Button variant="contained" fullWidth size="large" onClick={() => navigate('/login')} sx={{ py: 1.5 }}>
                Sign In
              </Button>
            </Box>
          )}
        </Paper>
      </Container>
    </Box>
  );
};

export default ResetPasswordPage;
