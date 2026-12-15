import React from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  Grid,
  LinearProgress,
  Paper,
  Skeleton,
  Step,
  StepContent,
  StepLabel,
  Stepper,
  Tooltip,
  Typography,
} from '@mui/material';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import CancelIcon from '@mui/icons-material/Cancel';
import HourglassEmptyIcon from '@mui/icons-material/HourglassEmpty';
import RadioButtonUncheckedIcon from '@mui/icons-material/RadioButtonUnchecked';
import VerifiedUserIcon from '@mui/icons-material/VerifiedUser';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { useQuery } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { getKycStatus } from '../api/kycApi';
import MainLayout from '../components/Layout/MainLayout';
import type { KycStatusResponse, KycVerificationStep } from '../types';

const kycSteps = [
  {
    key: 'DOCUMENT_SUBMITTED',
    label: 'Document Submitted',
    description: 'Identity documents have been uploaded and queued for review.',
    stepIndex: 0,
  },
  {
    key: 'UNDER_REVIEW',
    label: 'Under Review',
    description: 'Our compliance team is reviewing your documents.',
    stepIndex: 1,
  },
  {
    key: 'VERIFICATION_IN_PROGRESS',
    label: 'Verification',
    description: 'Automated and manual identity verification in progress.',
    stepIndex: 2,
  },
  {
    key: 'DECISION',
    label: 'Decision',
    description: 'Final compliance decision applied to your account.',
    stepIndex: 3,
  },
];

function getActiveStep(status: string): number {
  switch (status) {
    case 'PENDING': return -1;
    case 'DOCUMENT_SUBMITTED': return 0;
    case 'UNDER_REVIEW': return 1;
    case 'VERIFICATION_IN_PROGRESS': return 2;
    case 'APPROVED':
    case 'REJECTED':
    case 'FLAGGED': return 3;
    default: return -1;
  }
}

function StepIcon({ stepIndex, activeStep, status }: { stepIndex: number; activeStep: number; status: string }) {
  if (stepIndex < activeStep) {
    return <CheckCircleIcon sx={{ color: 'success.main', fontSize: 24 }} />;
  }
  if (stepIndex === activeStep) {
    if (status === 'REJECTED') return <CancelIcon sx={{ color: 'error.main', fontSize: 24 }} />;
    if (status === 'APPROVED') return <CheckCircleIcon sx={{ color: 'success.main', fontSize: 24 }} />;
    if (status === 'FLAGGED') return <CancelIcon sx={{ color: 'warning.main', fontSize: 24 }} />;
    return (
      <HourglassEmptyIcon
        sx={{
          color: 'warning.main',
          fontSize: 24,
          animation: 'pulse 1.5s ease-in-out infinite',
          '@keyframes pulse': {
            '0%, 100%': { opacity: 1 },
            '50%': { opacity: 0.5 },
          },
        }}
      />
    );
  }
  return <RadioButtonUncheckedIcon sx={{ color: 'text.disabled', fontSize: 24 }} />;
}

function VerificationStepRow({ step }: { step: KycVerificationStep }) {
  const icon =
    step.status === 'PASSED' ? (
      <CheckCircleIcon sx={{ color: 'success.main', fontSize: 20 }} />
    ) : step.status === 'FAILED' ? (
      <CancelIcon sx={{ color: 'error.main', fontSize: 20 }} />
    ) : step.status === 'IN_PROGRESS' ? (
      <HourglassEmptyIcon sx={{ color: 'warning.main', fontSize: 20 }} />
    ) : (
      <RadioButtonUncheckedIcon sx={{ color: 'text.disabled', fontSize: 20 }} />
    );

  return (
    <Box
      sx={{
        display: 'flex',
        alignItems: 'center',
        gap: 1.5,
        py: 1,
        borderBottom: '1px solid #F0F2F5',
        '&:last-child': { borderBottom: 'none' },
      }}
    >
      {icon}
      <Box flex={1}>
        <Typography variant="body2" fontWeight={500}>
          {step.stepName}
        </Typography>
        {step.message && (
          <Typography variant="caption" color="text.secondary">
            {step.message}
          </Typography>
        )}
      </Box>
      <Chip
        label={step.status.replace('_', ' ')}
        size="small"
        color={
          step.status === 'PASSED'
            ? 'success'
            : step.status === 'FAILED'
            ? 'error'
            : step.status === 'IN_PROGRESS'
            ? 'warning'
            : 'default'
        }
        sx={{ fontWeight: 600, fontSize: '0.7rem' }}
      />
    </Box>
  );
}

function RiskMeter({ score, level }: { score: number; level: string }) {
  const color =
    level === 'LOW' ? '#2E7D32' : level === 'MEDIUM' ? '#EF6C00' : '#C62828';
  return (
    <Box>
      <Box display="flex" justifyContent="space-between" alignItems="center" mb={1}>
        <Typography variant="caption" color="text.secondary">
          Risk Score
        </Typography>
        <Box display="flex" alignItems="center" gap={1}>
          <Typography variant="h5" fontWeight={700} sx={{ color }}>
            {score}
          </Typography>
          <Typography variant="caption" color="text.secondary">/ 100</Typography>
          <Chip
            label={level}
            size="small"
            sx={{
              bgcolor: `${color}18`,
              color,
              fontWeight: 700,
              fontSize: '0.7rem',
            }}
          />
        </Box>
      </Box>
      <Box sx={{ position: 'relative' }}>
        {/* Background gradient bar */}
        <Box
          sx={{
            height: 10,
            borderRadius: 5,
            background: 'linear-gradient(to right, #2E7D32 0%, #EF6C00 50%, #C62828 100%)',
            opacity: 0.2,
          }}
        />
        {/* Score indicator */}
        <Box
          sx={{
            position: 'absolute',
            top: 0,
            left: 0,
            width: '100%',
            height: 10,
            borderRadius: 5,
          }}
        >
          <LinearProgress
            variant="determinate"
            value={score}
            sx={{
              height: 10,
              borderRadius: 5,
              bgcolor: 'transparent',
              '& .MuiLinearProgress-bar': { bgcolor: color, borderRadius: 5 },
            }}
          />
        </Box>
        {/* Tick marks */}
        <Box
          sx={{
            display: 'flex',
            justifyContent: 'space-between',
            mt: 0.5,
          }}
        >
          {['0', '25', '50', '75', '100'].map((v) => (
            <Typography key={v} variant="caption" sx={{ fontSize: '0.65rem', color: 'text.disabled' }}>
              {v}
            </Typography>
          ))}
        </Box>
      </Box>
    </Box>
  );
}

const KycStatusPage: React.FC = () => {
  const { accountId } = useParams<{ accountId: string }>();
  const navigate = useNavigate();

  const { data: kycStatus, isLoading, error } = useQuery<KycStatusResponse>({
    queryKey: ['kycStatus', accountId],
    queryFn: () => getKycStatus(accountId!),
    enabled: Boolean(accountId),
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      if (status === 'APPROVED' || status === 'REJECTED') return false;
      return 5000; // poll every 5 seconds
    },
    staleTime: 4000,
  });

  if (isLoading) {
    return (
      <MainLayout>
        <Skeleton variant="rounded" height={120} sx={{ mb: 3, borderRadius: 3 }} />
        <Grid container spacing={3}>
          <Grid item xs={12} md={7}>
            <Skeleton variant="rounded" height={400} sx={{ borderRadius: 3 }} />
          </Grid>
          <Grid item xs={12} md={5}>
            <Skeleton variant="rounded" height={400} sx={{ borderRadius: 3 }} />
          </Grid>
        </Grid>
      </MainLayout>
    );
  }

  if (error || !kycStatus) {
    return (
      <MainLayout>
        <Alert severity="warning" sx={{ borderRadius: 2, mb: 2 }}>
          KYC information is not yet available for this account. Verification will begin automatically.
        </Alert>
        <Button
          variant="outlined"
          startIcon={<ArrowBackIcon />}
          onClick={() => navigate(-1)}
        >
          Go Back
        </Button>
      </MainLayout>
    );
  }

  const activeStep = getActiveStep(kycStatus.status);
  const isComplete = ['APPROVED', 'REJECTED', 'FLAGGED'].includes(kycStatus.status);

  const statusConfig = {
    APPROVED: { color: 'success' as const, label: 'Approved', message: 'Your identity has been verified. Your account is now active.' },
    REJECTED: { color: 'error' as const, label: 'Rejected', message: kycStatus.rejectionReason ?? 'Your KYC verification was rejected. Please contact support.' },
    FLAGGED: { color: 'warning' as const, label: 'Flagged', message: 'Your account has been flagged for additional review.' },
    VERIFICATION_IN_PROGRESS: { color: 'info' as const, label: 'In Progress', message: 'Verification is in progress. This usually takes a few minutes.' },
    UNDER_REVIEW: { color: 'info' as const, label: 'Under Review', message: 'Your documents are being reviewed by our compliance team.' },
    DOCUMENT_SUBMITTED: { color: 'info' as const, label: 'Documents Submitted', message: 'Your documents have been submitted and are queued for review.' },
    PENDING: { color: 'default' as const, label: 'Pending', message: 'KYC verification will begin shortly.' },
  }[kycStatus.status] ?? { color: 'default' as const, label: kycStatus.status, message: '' };

  return (
    <MainLayout>
      <Box>
        <Box display="flex" alignItems="center" gap={1} mb={3}>
          <Button
            variant="text"
            startIcon={<ArrowBackIcon />}
            onClick={() => navigate(-1)}
            sx={{ color: 'text.secondary' }}
          >
            Back
          </Button>
        </Box>

        {/* Status banner */}
        <Card
          sx={{
            mb: 3,
            borderRadius: 3,
            background:
              kycStatus.status === 'APPROVED'
                ? 'linear-gradient(135deg, #2E7D32 0%, #388E3C 100%)'
                : kycStatus.status === 'REJECTED'
                ? 'linear-gradient(135deg, #C62828 0%, #D32F2F 100%)'
                : 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
            color: '#fff',
          }}
        >
          <CardContent sx={{ p: { xs: 3, sm: 4 } }}>
            <Box display="flex" alignItems="center" gap={2}>
              <VerifiedUserIcon sx={{ fontSize: 40, opacity: 0.9 }} />
              <Box>
                <Typography variant="h5" fontWeight={700}>
                  KYC Verification Status
                </Typography>
                <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.8)', mt: 0.5 }}>
                  Account: {accountId}
                </Typography>
              </Box>
              <Box ml="auto">
                <Chip
                  label={statusConfig.label}
                  sx={{
                    bgcolor: 'rgba(255,255,255,0.2)',
                    color: '#fff',
                    fontWeight: 700,
                    fontSize: '0.875rem',
                    height: 32,
                  }}
                />
              </Box>
            </Box>
            {!isComplete && (
              <Box mt={2}>
                <LinearProgress
                  color="inherit"
                  sx={{
                    height: 4,
                    borderRadius: 2,
                    bgcolor: 'rgba(255,255,255,0.2)',
                    '& .MuiLinearProgress-bar': { bgcolor: 'rgba(255,255,255,0.8)' },
                  }}
                />
                <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.65)', mt: 0.5, display: 'block' }}>
                  Auto-refreshing every 5 seconds…
                </Typography>
              </Box>
            )}
          </CardContent>
        </Card>

        {statusConfig.message && (
          <Alert
            severity={
              kycStatus.status === 'APPROVED'
                ? 'success'
                : kycStatus.status === 'REJECTED'
                ? 'error'
                : kycStatus.status === 'FLAGGED'
                ? 'warning'
                : 'info'
            }
            sx={{ borderRadius: 2, mb: 3 }}
          >
            {statusConfig.message}
          </Alert>
        )}

        <Grid container spacing={3}>
          {/* KYC Timeline Stepper */}
          <Grid item xs={12} md={7}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Verification Timeline
              </Typography>
              <Divider sx={{ mb: 3 }} />
              <Stepper activeStep={activeStep} orientation="vertical">
                {kycSteps.map((step) => (
                  <Step key={step.key}>
                    <StepLabel
                      StepIconComponent={() => (
                        <StepIcon
                          stepIndex={step.stepIndex}
                          activeStep={activeStep}
                          status={kycStatus.status}
                        />
                      )}
                    >
                      <Typography variant="subtitle2" fontWeight={600}>
                        {step.label}
                      </Typography>
                    </StepLabel>
                    <StepContent>
                      <Typography variant="body2" color="text.secondary">
                        {step.description}
                      </Typography>
                    </StepContent>
                  </Step>
                ))}
              </Stepper>
            </Paper>
          </Grid>

          {/* Right panel */}
          <Grid item xs={12} md={5}>
            {/* Risk Score */}
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Risk Assessment
              </Typography>
              <Divider sx={{ mb: 2.5 }} />
              <RiskMeter score={kycStatus.riskScore} level={kycStatus.riskLevel} />
            </Paper>

            {/* Verification Steps */}
            {kycStatus.verificationSteps && kycStatus.verificationSteps.length > 0 && (
              <Paper elevation={1} sx={{ p: 3, borderRadius: 3, mb: 3 }}>
                <Typography variant="h6" fontWeight={600} gutterBottom>
                  Verification Checks
                </Typography>
                <Divider sx={{ mb: 2 }} />
                <Box>
                  {kycStatus.verificationSteps.map((step, i) => (
                    <VerificationStepRow key={i} step={step} />
                  ))}
                </Box>
              </Paper>
            )}

            {/* Timeline info */}
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>
                Timeline
              </Typography>
              <Divider sx={{ mb: 2 }} />
              <Box display="flex" flexDirection="column" gap={1.5}>
                <Box>
                  <Typography variant="caption" color="text.secondary">Submitted At</Typography>
                  <Typography variant="body2" fontWeight={500}>
                    {new Date(kycStatus.submittedAt).toLocaleString()}
                  </Typography>
                </Box>
                <Box>
                  <Typography variant="caption" color="text.secondary">Last Updated</Typography>
                  <Typography variant="body2" fontWeight={500}>
                    {new Date(kycStatus.updatedAt).toLocaleString()}
                  </Typography>
                </Box>
                {kycStatus.expiresAt && (
                  <Box>
                    <Typography variant="caption" color="text.secondary">Expires At</Typography>
                    <Typography variant="body2" fontWeight={500}>
                      {new Date(kycStatus.expiresAt).toLocaleString()}
                    </Typography>
                  </Box>
                )}
                <Tooltip title="Unique KYC case identifier">
                  <Box>
                    <Typography variant="caption" color="text.secondary">KYC Reference</Typography>
                    <Typography variant="body2" fontWeight={500} sx={{ wordBreak: 'break-all', fontSize: '0.78rem' }}>
                      {kycStatus.kycId}
                    </Typography>
                  </Box>
                </Tooltip>
              </Box>
            </Paper>
          </Grid>
        </Grid>
      </Box>
    </MainLayout>
  );
};

export default KycStatusPage;
