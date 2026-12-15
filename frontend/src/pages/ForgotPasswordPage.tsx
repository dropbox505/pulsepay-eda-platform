import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Container,
  IconButton,
  InputAdornment,
  Link,
  Paper,
  TextField,
  Typography,
} from '@mui/material';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import EmailIcon from '@mui/icons-material/Email';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useMutation } from '@tanstack/react-query';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
import { forgotPassword } from '../api/userApi';

const schema = z.object({
  email: z.string().email('Please enter a valid email address'),
});
type FormData = z.infer<typeof schema>;

const ForgotPasswordPage: React.FC = () => {
  const [submitted, setSubmitted] = useState(false);
  const [submittedEmail, setSubmittedEmail] = useState('');
  const navigate = useNavigate();

  const { register, handleSubmit, formState: { errors } } = useForm<FormData>({
    resolver: zodResolver(schema),
  });

  const mutation = useMutation({
    mutationFn: (data: FormData) => forgotPassword(data.email),
    onSuccess: (_, variables) => {
      setSubmittedEmail(variables.email);
      setSubmitted(true);
    },
  });

  const onSubmit = (data: FormData) => mutation.mutate(data);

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
          <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.7)', mt: 0.5 }}>
            Password Recovery
          </Typography>
        </Box>

        <Paper elevation={0} sx={{ p: 4, borderRadius: 3, bgcolor: '#fff', boxShadow: '0 20px 60px rgba(0,0,0,0.3)' }}>
          {!submitted ? (
            <>
              <Box display="flex" alignItems="center" gap={1} mb={0.5}>
                <IconButton size="small" onClick={() => navigate('/login')} sx={{ color: 'text.secondary' }}>
                  <ArrowBackIcon fontSize="small" />
                </IconButton>
                <Typography variant="h5" fontWeight={700} color="primary">Forgot Password</Typography>
              </Box>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3, pl: 0.5 }}>
                Enter your email address and we'll send you a link to reset your password.
              </Typography>

              {mutation.isError && (
                <Alert severity="error" sx={{ mb: 3, borderRadius: 2 }}>
                  {(mutation.error as Error).message}
                </Alert>
              )}

              <Box component="form" onSubmit={handleSubmit(onSubmit)}>
                <TextField
                  {...register('email')}
                  label="Email Address"
                  type="email"
                  fullWidth
                  autoFocus
                  autoComplete="email"
                  error={Boolean(errors.email)}
                  helperText={errors.email?.message}
                  InputProps={{
                    startAdornment: (
                      <InputAdornment position="start">
                        <EmailIcon color="action" fontSize="small" />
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
                  {mutation.isPending ? <CircularProgress size={24} color="inherit" /> : 'Send Reset Link'}
                </Button>
              </Box>

              <Box textAlign="center" mt={3}>
                <Typography variant="body2" color="text.secondary">
                  Remember your password?{' '}
                  <Link component={RouterLink} to="/login" fontWeight={600}>
                    Sign in
                  </Link>
                </Typography>
              </Box>
            </>
          ) : (
            <Box textAlign="center">
              <Box
                sx={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  width: 72, height: 72,
                  borderRadius: '50%',
                  bgcolor: '#E8F5E9',
                  mb: 2,
                }}
              >
                <CheckCircleIcon sx={{ fontSize: 40, color: '#4CAF50' }} />
              </Box>
              <Typography variant="h5" fontWeight={700} color="primary" gutterBottom>
                Check Your Email
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                We've sent a password reset link to{' '}
                <Box component="span" fontWeight={600} color="primary.main">{submittedEmail}</Box>.
                The link expires in 60 minutes.
              </Typography>
              <Button variant="contained" fullWidth size="large" onClick={() => navigate('/login')} sx={{ py: 1.5, mb: 2 }}>
                Back to Login
              </Button>
              <Button
                variant="text"
                fullWidth
                onClick={() => { setSubmitted(false); }}
              >
                Didn't receive it? Try again
              </Button>
            </Box>
          )}
        </Paper>
      </Container>
    </Box>
  );
};

export default ForgotPasswordPage;
