import React from 'react';
import {
  Box,
  Step,
  StepContent,
  StepLabel,
  Stepper,
  Typography,
  Chip,
} from '@mui/material';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import CancelIcon from '@mui/icons-material/Cancel';
import HourglassEmptyIcon from '@mui/icons-material/HourglassEmpty';
import RadioButtonUncheckedIcon from '@mui/icons-material/RadioButtonUnchecked';
import type { KycStatusResponse } from '../../types';

interface KycStatusStepperProps {
  kycStatus: KycStatusResponse | undefined;
  compact?: boolean;
}

const kycSteps = [
  { key: 'DOCUMENT_SUBMITTED', label: 'Document Submitted', description: 'Identity documents uploaded' },
  { key: 'UNDER_REVIEW', label: 'Under Review', description: 'Documents being reviewed by compliance team' },
  { key: 'VERIFICATION_IN_PROGRESS', label: 'Verification', description: 'Identity verification in progress' },
  { key: 'DECISION', label: 'Decision', description: 'Final KYC decision applied' },
];

function getStepIndex(status: string): number {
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

function getStepIcon(status: string | undefined, stepIndex: number, currentStep: number, isFinal: boolean) {
  if (stepIndex < currentStep) {
    return <CheckCircleIcon sx={{ color: 'success.main', fontSize: 24 }} />;
  }
  if (stepIndex === currentStep) {
    if (isFinal && status === 'REJECTED') {
      return <CancelIcon sx={{ color: 'error.main', fontSize: 24 }} />;
    }
    if (isFinal && status === 'APPROVED') {
      return <CheckCircleIcon sx={{ color: 'success.main', fontSize: 24 }} />;
    }
    return <HourglassEmptyIcon sx={{ color: 'warning.main', fontSize: 24, animation: 'spin 2s linear infinite', '@keyframes spin': { from: { transform: 'rotate(0deg)' }, to: { transform: 'rotate(360deg)' } } }} />;
  }
  return <RadioButtonUncheckedIcon sx={{ color: 'text.disabled', fontSize: 24 }} />;
}

const KycStatusStepper: React.FC<KycStatusStepperProps> = ({ kycStatus, compact = false }) => {
  if (!kycStatus) {
    return (
      <Box sx={{ p: 2, textAlign: 'center' }}>
        <Typography variant="body2" color="text.secondary">
          KYC information not available
        </Typography>
      </Box>
    );
  }

  const currentStep = getStepIndex(kycStatus.status);
  const isFinalStatus = ['APPROVED', 'REJECTED', 'FLAGGED'].includes(kycStatus.status);

  return (
    <Box>
      {!compact && (
        <Box display="flex" justifyContent="space-between" alignItems="center" mb={2}>
          <Typography variant="subtitle2" color="text.secondary">
            KYC Progress
          </Typography>
          <Chip
            label={kycStatus.status.replace('_', ' ')}
            color={
              kycStatus.status === 'APPROVED'
                ? 'success'
                : kycStatus.status === 'REJECTED'
                ? 'error'
                : kycStatus.status === 'FLAGGED'
                ? 'warning'
                : 'info'
            }
            size="small"
            sx={{ fontWeight: 700 }}
          />
        </Box>
      )}
      <Stepper
        activeStep={currentStep}
        orientation={compact ? 'horizontal' : 'vertical'}
        sx={{ '& .MuiStepLabel-label': { fontSize: compact ? '0.75rem' : '0.9rem' } }}
      >
        {kycSteps.map((step, index) => (
          <Step key={step.key} completed={index < currentStep || (index === currentStep && isFinalStatus && kycStatus.status === 'APPROVED')}>
            <StepLabel
              StepIconComponent={() =>
                getStepIcon(kycStatus.status, index, currentStep, index === kycSteps.length - 1)
              }
            >
              {step.label}
            </StepLabel>
            {!compact && (
              <StepContent>
                <Typography variant="body2" color="text.secondary">
                  {step.description}
                </Typography>
              </StepContent>
            )}
          </Step>
        ))}
      </Stepper>
    </Box>
  );
};

export default KycStatusStepper;
