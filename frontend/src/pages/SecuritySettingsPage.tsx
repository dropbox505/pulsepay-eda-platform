import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Divider,
  IconButton,
  InputAdornment,
  Paper,
  TextField,
  Typography,
} from '@mui/material';
import LockIcon from '@mui/icons-material/Lock';
import VisibilityIcon from '@mui/icons-material/Visibility';
import VisibilityOffIcon from '@mui/icons-material/VisibilityOff';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import MainLayout from '../components/Layout/MainLayout';
import { changePassword } from '../api/userApi';
import { logoutAll } from '../api/authApi';
import { useDispatch } from 'react-redux';
import { logout } from '../store/authSlice';

const schema = z
  .object({
    currentPassword: z.string().min(1, 'Current password is required'),
    newPassword: z
      .string()
      .min(8, 'Must be at least 8 characters')
      .regex(/[A-Z]/, 'Must contain an uppercase letter')
      .regex(/[a-z]/, 'Must contain a lowercase letter')
      .regex(/\d/, 'Must contain a number')
      .regex(/[@$!%*?&]/, 'Must contain a special character (@$!%*?&)'),
    confirmPassword: z.string().min(1, 'Please confirm your new password'),
  })
  .refine((d) => d.newPassword === d.confirmPassword, {
    message: 'Passwords do not match',
    path: ['confirmPassword'],
  });

type FormData = z.infer<typeof schema>;

const PasswordStrengthBar: React.FC<{ password: string }> = ({ password }) => {
  const checks = [
    { label: 'At least 8 characters', pass: password.length >= 8 },
    { label: 'Uppercase letter', pass: /[A-Z]/.test(password) },
    { label: 'Lowercase letter', pass: /[a-z]/.test(password) },
    { label: 'Number', pass: /\d/.test(password) },
    { label: 'Special character', pass: /[@$!%*?&]/.test(password) },
  ];
  const score = checks.filter((c) => c.pass).length;
  const color = score <= 2 ? '#EF5350' : score <= 3 ? '#FF9800' : '#4CAF50';

  return (
    <Box mt={1}>
      <Box display="flex" gap={0.5} mb={1}>
        {[1, 2, 3, 4, 5].map((n) => (
          <Box
            key={n}
            sx={{
              flex: 1,
              height: 4,
              borderRadius: 2,
              bgcolor: n <= score ? color : '#E0E4EC',
              transition: 'background-color 0.2s',
            }}
          />
        ))}
      </Box>
      <Box display="flex" flexWrap="wrap" gap={1}>
        {checks.map((c) => (
          <Box key={c.label} display="flex" alignItems="center" gap={0.5}>
            <CheckCircleIcon sx={{ fontSize: 12, color: c.pass ? '#4CAF50' : '#B0BEC5' }} />
            <Typography variant="caption" color={c.pass ? 'text.primary' : 'text.secondary'}>
              {c.label}
            </Typography>
          </Box>
        ))}
      </Box>
    </Box>
  );
};

const SecuritySettingsPage: React.FC = () => {
  const navigate = useNavigate();
  const dispatch = useDispatch();
  const [showCurrent, setShowCurrent] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [successMsg, setSuccessMsg] = useState('');

  const { register, handleSubmit, watch, reset, formState: { errors } } = useForm<FormData>({
    resolver: zodResolver(schema),
  });
  const newPassword = watch('newPassword', '');

  const mutation = useMutation({
    mutationFn: changePassword,
    onSuccess: () => {
      setSuccessMsg('Password changed successfully.');
      reset();
      setTimeout(() => setSuccessMsg(''), 5000);
    },
  });

  const logoutAllMutation = useMutation({
    mutationFn: logoutAll,
    onSuccess: () => {
      dispatch(logout());
      navigate('/login');
    },
  });

  const onSubmit = (data: FormData) => mutation.mutate(data);

  return (
    <MainLayout>
      <Box maxWidth={700} mx="auto">
        <Box display="flex" alignItems="center" gap={1} mb={3}>
          <IconButton onClick={() => navigate('/profile')} size="small">
            <ArrowBackIcon />
          </IconButton>
          <Box>
            <Typography variant="h5" fontWeight={700}>Security Settings</Typography>
            <Typography variant="body2" color="text.secondary">Manage your password and security preferences</Typography>
          </Box>
        </Box>

        {successMsg && (
          <Alert severity="success" sx={{ mb: 3, borderRadius: 2 }} onClose={() => setSuccessMsg('')}>
            {successMsg}
          </Alert>
        )}

        {mutation.isError && (
          <Alert severity="error" sx={{ mb: 3, borderRadius: 2 }}>
            {(mutation.error as Error).message}
          </Alert>
        )}

        <Paper elevation={1} sx={{ p: 3, borderRadius: 3, mb: 3 }}>
          <Box display="flex" alignItems="center" gap={1.5} mb={3}>
            <LockIcon color="primary" />
            <Typography variant="h6" fontWeight={600}>Change Password</Typography>
          </Box>

          <Box component="form" onSubmit={handleSubmit(onSubmit)}>
            <TextField
              {...register('currentPassword')}
              label="Current Password"
              type={showCurrent ? 'text' : 'password'}
              fullWidth
              error={Boolean(errors.currentPassword)}
              helperText={errors.currentPassword?.message}
              InputProps={{
                endAdornment: (
                  <InputAdornment position="end">
                    <IconButton size="small" onClick={() => setShowCurrent(!showCurrent)}>
                      {showCurrent ? <VisibilityOffIcon fontSize="small" /> : <VisibilityIcon fontSize="small" />}
                    </IconButton>
                  </InputAdornment>
                ),
              }}
              sx={{ mb: 2.5 }}
            />

            <TextField
              {...register('newPassword')}
              label="New Password"
              type={showNew ? 'text' : 'password'}
              fullWidth
              error={Boolean(errors.newPassword)}
              helperText={errors.newPassword?.message}
              InputProps={{
                endAdornment: (
                  <InputAdornment position="end">
                    <IconButton size="small" onClick={() => setShowNew(!showNew)}>
                      {showNew ? <VisibilityOffIcon fontSize="small" /> : <VisibilityIcon fontSize="small" />}
                    </IconButton>
                  </InputAdornment>
                ),
              }}
              sx={{ mb: 1 }}
            />
            <PasswordStrengthBar password={newPassword} />

            <TextField
              {...register('confirmPassword')}
              label="Confirm New Password"
              type={showConfirm ? 'text' : 'password'}
              fullWidth
              error={Boolean(errors.confirmPassword)}
              helperText={errors.confirmPassword?.message}
              InputProps={{
                endAdornment: (
                  <InputAdornment position="end">
                    <IconButton size="small" onClick={() => setShowConfirm(!showConfirm)}>
                      {showConfirm ? <VisibilityOffIcon fontSize="small" /> : <VisibilityIcon fontSize="small" />}
                    </IconButton>
                  </InputAdornment>
                ),
              }}
              sx={{ mt: 2.5, mb: 3 }}
            />

            <Button
              type="submit"
              variant="contained"
              fullWidth
              size="large"
              disabled={mutation.isPending}
              sx={{ py: 1.5 }}
            >
              {mutation.isPending ? <CircularProgress size={24} color="inherit" /> : 'Update Password'}
            </Button>
          </Box>
        </Paper>

        <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
          <Typography variant="h6" fontWeight={600} gutterBottom>Active Sessions</Typography>
          <Typography variant="body2" color="text.secondary" mb={2}>
            Sign out from all devices to revoke all active sessions and refresh tokens.
          </Typography>
          <Divider sx={{ mb: 2 }} />
          <Box display="flex" justifyContent="space-between" alignItems="center">
            <Box>
              <Typography variant="body2" fontWeight={500}>Current session</Typography>
              <Typography variant="caption" color="text.secondary">Active now</Typography>
            </Box>
            <Typography variant="caption" color="success.main" fontWeight={600}>Current</Typography>
          </Box>
          {logoutAllMutation.isError && (
            <Alert severity="error" sx={{ mt: 2, borderRadius: 2 }}>
              {(logoutAllMutation.error as Error).message}
            </Alert>
          )}
          <Button
            variant="outlined"
            color="error"
            fullWidth
            sx={{ mt: 3 }}
            disabled={logoutAllMutation.isPending}
            onClick={() => logoutAllMutation.mutate()}
          >
            {logoutAllMutation.isPending ? <CircularProgress size={20} color="inherit" /> : 'Sign Out All Devices'}
          </Button>
        </Paper>
      </Box>
    </MainLayout>
  );
};

export default SecuritySettingsPage;
