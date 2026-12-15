import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Container,
  Divider,
  Grid,
  Paper,
  Step,
  StepLabel,
  Stepper,
  TextField,
  Typography,
} from '@mui/material';
import AccountBalanceIcon from '@mui/icons-material/AccountBalance';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useNavigate, Link as RouterLink } from 'react-router-dom';
import {
  registerStep1Schema,
  registerStep2Schema,
  type RegisterStep1Data,
  type RegisterStep2Data,
} from '../schemas/validationSchemas';
import { register as registerApi } from '../api/authApi';

const STEPS = ['Personal Info', 'Contact & Identity', 'Review & Submit'];

const RegisterPage: React.FC = () => {
  const [activeStep, setActiveStep] = useState(0);
  const [step1Data, setStep1Data] = useState<RegisterStep1Data | null>(null);
  const [step2Data, setStep2Data] = useState<RegisterStep2Data | null>(null);
  const [success, setSuccess] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const navigate = useNavigate();

  const step1Form = useForm<RegisterStep1Data>({
    resolver: zodResolver(registerStep1Schema),
    defaultValues: { firstName: '', lastName: '', email: '', dateOfBirth: '' },
  });

  const step2Form = useForm<RegisterStep2Data>({
    resolver: zodResolver(registerStep2Schema),
    defaultValues: { phone: '', password: '', nationalId: '', address: '' },
  });

  const registerMutation = useMutation({
    mutationFn: () =>
      registerApi({
        ...step1Data!,
        phoneNumber: step2Data!.phone,
        password: step2Data!.password,
        nationalId: step2Data!.nationalId,
        address: step2Data!.address,
      }),
    onSuccess: () => {
      setSuccess(true);
      setTimeout(() => navigate('/login'), 3000);
    },
    onError: (error: Error) => {
      setErrorMsg(error.message || 'Registration failed. Please try again.');
    },
  });

  const handleStep1Submit = (data: RegisterStep1Data) => {
    setStep1Data(data);
    setActiveStep(1);
  };

  const handleStep2Submit = (data: RegisterStep2Data) => {
    setStep2Data(data);
    setActiveStep(2);
  };

  const handleBack = () => {
    setActiveStep((prev) => prev - 1);
    setErrorMsg('');
  };

  const handleSubmit = () => {
    setErrorMsg('');
    registerMutation.mutate();
  };

  if (success) {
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
        <Paper elevation={0} sx={{ p: 6, borderRadius: 3, textAlign: 'center', maxWidth: 480, width: '100%' }}>
          <CheckCircleIcon sx={{ fontSize: 80, color: 'success.main', mb: 2 }} />
          <Typography variant="h4" fontWeight={700} color="primary" gutterBottom>
            Account Created!
          </Typography>
          <Typography variant="body1" color="text.secondary" sx={{ mb: 3 }}>
            Your registration is complete. Redirecting to the login page…
          </Typography>
          <CircularProgress size={24} sx={{ color: 'primary.main' }} />
        </Paper>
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
      <Container maxWidth="sm" sx={{ position: 'relative', zIndex: 1 }}>
        {/* Logo */}
        <Box textAlign="center" mb={3}>
          <Box
            sx={{
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              width: 64,
              height: 64,
              borderRadius: '50%',
              bgcolor: 'rgba(255,255,255,0.15)',
              mb: 1.5,
            }}
          >
            <AccountBalanceIcon sx={{ fontSize: 32, color: '#fff' }} />
          </Box>
          <Typography variant="h4" fontWeight={700} color="#fff">
            Create Account
          </Typography>
          <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.7)', mt: 0.5 }}>
            Complete all steps to open your account
          </Typography>
        </Box>

        <Paper elevation={0} sx={{ p: { xs: 3, sm: 4 }, borderRadius: 3, bgcolor: '#fff', boxShadow: '0 20px 60px rgba(0,0,0,0.3)' }}>
          {/* Stepper */}
          <Stepper activeStep={activeStep} sx={{ mb: 4 }}>
            {STEPS.map((label) => (
              <Step key={label}>
                <StepLabel>{label}</StepLabel>
              </Step>
            ))}
          </Stepper>

          {errorMsg && (
            <Alert severity="error" sx={{ mb: 3, borderRadius: 2 }} onClose={() => setErrorMsg('')}>
              {errorMsg}
            </Alert>
          )}

          {/* Step 1: Personal Info */}
          {activeStep === 0 && (
            <Box component="form" onSubmit={step1Form.handleSubmit(handleStep1Submit)}>
              <Typography variant="h6" fontWeight={600} color="primary" gutterBottom>
                Personal Information
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                Please provide your legal name as it appears on your ID.
              </Typography>

              <Grid container spacing={2}>
                <Grid item xs={12} sm={6}>
                  <TextField
                    {...step1Form.register('firstName')}
                    label="First Name"
                    fullWidth
                    autoFocus
                    error={Boolean(step1Form.formState.errors.firstName)}
                    helperText={step1Form.formState.errors.firstName?.message}
                  />
                </Grid>
                <Grid item xs={12} sm={6}>
                  <TextField
                    {...step1Form.register('lastName')}
                    label="Last Name"
                    fullWidth
                    error={Boolean(step1Form.formState.errors.lastName)}
                    helperText={step1Form.formState.errors.lastName?.message}
                  />
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    {...step1Form.register('email')}
                    label="Email Address"
                    type="email"
                    fullWidth
                    autoComplete="email"
                    error={Boolean(step1Form.formState.errors.email)}
                    helperText={step1Form.formState.errors.email?.message}
                  />
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    {...step1Form.register('dateOfBirth')}
                    label="Date of Birth"
                    type="date"
                    fullWidth
                    InputLabelProps={{ shrink: true }}
                    error={Boolean(step1Form.formState.errors.dateOfBirth)}
                    helperText={step1Form.formState.errors.dateOfBirth?.message ?? 'Must be 18 years or older'}
                  />
                </Grid>
              </Grid>

              <Box display="flex" justifyContent="flex-end" mt={4}>
                <Button type="submit" variant="contained" size="large" sx={{ px: 4 }}>
                  Next: Contact Info
                </Button>
              </Box>
            </Box>
          )}

          {/* Step 2: Contact & Identity */}
          {activeStep === 1 && (
            <Box component="form" onSubmit={step2Form.handleSubmit(handleStep2Submit)}>
              <Typography variant="h6" fontWeight={600} color="primary" gutterBottom>
                Contact & Identity
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                Your phone number will be used for OTP authentication.
              </Typography>

              <Grid container spacing={2}>
                <Grid item xs={12}>
                  <TextField
                    {...step2Form.register('phone')}
                    label="Phone Number"
                    placeholder="+1234567890"
                    fullWidth
                    autoFocus
                    error={Boolean(step2Form.formState.errors.phone)}
                    helperText={step2Form.formState.errors.phone?.message ?? 'Include country code (e.g. +919876543210)'}
                  />
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    {...step2Form.register('password')}
                    label="Password"
                    type="password"
                    fullWidth
                    autoComplete="new-password"
                    error={Boolean(step2Form.formState.errors.password)}
                    helperText={step2Form.formState.errors.password?.message ?? 'Min 8 chars with uppercase, lowercase, number, special character'}
                  />
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    {...step2Form.register('nationalId')}
                    label="National ID / Passport Number"
                    fullWidth
                    inputProps={{ style: { textTransform: 'uppercase' } }}
                    error={Boolean(step2Form.formState.errors.nationalId)}
                    helperText={step2Form.formState.errors.nationalId?.message ?? 'Minimum 5 characters'}
                  />
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    {...step2Form.register('address')}
                    label="Residential Address"
                    multiline
                    rows={3}
                    fullWidth
                    placeholder="123 Main Street, City, State, ZIP"
                    error={Boolean(step2Form.formState.errors.address)}
                    helperText={step2Form.formState.errors.address?.message ?? 'Full address including city and postal code'}
                  />
                </Grid>
              </Grid>

              <Box display="flex" justifyContent="space-between" mt={4}>
                <Button variant="outlined" size="large" onClick={handleBack} sx={{ px: 4 }}>
                  Back
                </Button>
                <Button type="submit" variant="contained" size="large" sx={{ px: 4 }}>
                  Next: Review
                </Button>
              </Box>
            </Box>
          )}

          {/* Step 3: Review & Submit */}
          {activeStep === 2 && step1Data && step2Data && (
            <Box>
              <Typography variant="h6" fontWeight={600} color="primary" gutterBottom>
                Review Your Information
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                Please verify your details before submitting.
              </Typography>

              {/* Review section */}
              <Box sx={{ bgcolor: '#F8FAFC', borderRadius: 2, p: 2.5, mb: 2 }}>
                <Typography variant="overline" color="text.secondary" sx={{ display: 'block', mb: 1.5 }}>
                  Personal Information
                </Typography>
                <Grid container spacing={1.5}>
                  {[
                    { label: 'First Name', value: step1Data.firstName },
                    { label: 'Last Name', value: step1Data.lastName },
                    { label: 'Email', value: step1Data.email },
                    { label: 'Date of Birth', value: new Date(step1Data.dateOfBirth).toLocaleDateString() },
                  ].map(({ label, value }) => (
                    <Grid item xs={12} sm={6} key={label}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        {label}
                      </Typography>
                      <Typography variant="body2" fontWeight={500}>
                        {value}
                      </Typography>
                    </Grid>
                  ))}
                </Grid>
              </Box>

              <Box sx={{ bgcolor: '#F8FAFC', borderRadius: 2, p: 2.5, mb: 3 }}>
                <Typography variant="overline" color="text.secondary" sx={{ display: 'block', mb: 1.5 }}>
                  Contact & Identity
                </Typography>
                <Grid container spacing={1.5}>
                  {[
                    { label: 'Phone', value: step2Data.phone },
                    { label: 'National ID', value: step2Data.nationalId },
                    { label: 'Address', value: step2Data.address },
                  ].map(({ label, value }) => (
                    <Grid item xs={12} sm={label === 'Address' ? 12 : 6} key={label}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        {label}
                      </Typography>
                      <Typography variant="body2" fontWeight={500}>
                        {value}
                      </Typography>
                    </Grid>
                  ))}
                </Grid>
              </Box>

              <Divider sx={{ mb: 3 }} />

              <Box display="flex" justifyContent="space-between">
                <Button variant="outlined" size="large" onClick={handleBack} sx={{ px: 4 }}>
                  Back
                </Button>
                <Button
                  variant="contained"
                  size="large"
                  onClick={handleSubmit}
                  disabled={registerMutation.isPending}
                  sx={{ px: 4 }}
                >
                  {registerMutation.isPending ? (
                    <CircularProgress size={24} color="inherit" />
                  ) : (
                    'Create Account'
                  )}
                </Button>
              </Box>
            </Box>
          )}

          <Box textAlign="center" mt={3}>
            <Typography variant="body2" color="text.secondary">
              Already have an account?{' '}
              <RouterLink to="/login" style={{ color: '#1A237E', fontWeight: 600, textDecoration: 'none' }}>
                Sign in
              </RouterLink>
            </Typography>
          </Box>
        </Paper>
      </Container>
    </Box>
  );
};

export default RegisterPage;
