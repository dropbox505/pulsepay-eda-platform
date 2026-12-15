import React from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Divider,
  Grid,
  Paper,
  Skeleton,
  Tooltip,
  Typography,
} from '@mui/material';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import WarningIcon from '@mui/icons-material/Warning';
import InfoIcon from '@mui/icons-material/Info';
import ErrorIcon from '@mui/icons-material/Error';
import VerifiedIcon from '@mui/icons-material/Verified';
import GppBadIcon from '@mui/icons-material/GppBad';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { useQuery } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { getAuditTrail } from '../api/auditApi';
import MainLayout from '../components/Layout/MainLayout';
import type { AuditEvent, AuditTrailResponse } from '../types';

function getEventConfig(eventType: string): { color: string; bgColor: string; label: string } {
  if (eventType.includes('APPROVED') || eventType.includes('ACTIVE') || eventType.includes('SUCCESS')) {
    return { color: '#2E7D32', bgColor: '#E8F5E9', label: eventType };
  }
  if (eventType.includes('REJECTED') || eventType.includes('FAILED') || eventType.includes('FRAUD')) {
    return { color: '#C62828', bgColor: '#FFEBEE', label: eventType };
  }
  if (eventType.includes('PENDING') || eventType.includes('REVIEW') || eventType.includes('WARNING')) {
    return { color: '#EF6C00', bgColor: '#FFF3E0', label: eventType };
  }
  if (eventType.includes('OPENED') || eventType.includes('CREATED') || eventType.includes('REGISTERED')) {
    return { color: '#1A237E', bgColor: '#E8EAF6', label: eventType };
  }
  return { color: '#455A64', bgColor: '#ECEFF1', label: eventType };
}

function getStatusIcon(status: string) {
  switch (status) {
    case 'SUCCESS': return <CheckCircleIcon sx={{ fontSize: 18, color: '#2E7D32' }} />;
    case 'FAILURE': return <ErrorIcon sx={{ fontSize: 18, color: '#C62828' }} />;
    case 'WARNING': return <WarningIcon sx={{ fontSize: 18, color: '#EF6C00' }} />;
    default: return <InfoIcon sx={{ fontSize: 18, color: '#1565C0' }} />;
  }
}

function formatTimestamp(ts: string): { date: string; time: string } {
  const d = new Date(ts);
  return {
    date: d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }),
    time: d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', second: '2-digit' }),
  };
}

const AuditEventRow: React.FC<{ event: AuditEvent; isLast: boolean }> = ({ event, isLast }) => {
  const config = getEventConfig(event.eventType);
  const { date, time } = formatTimestamp(event.timestamp);

  return (
    <Box
      sx={{
        display: 'flex',
        gap: 2,
        pb: isLast ? 0 : 3,
        position: 'relative',
        '&::before': isLast
          ? {}
          : {
              content: '""',
              position: 'absolute',
              left: 20,
              top: 40,
              bottom: 0,
              width: 2,
              bgcolor: '#E8EBF0',
            },
      }}
    >
      {/* Timeline dot */}
      <Box
        sx={{
          width: 42,
          height: 42,
          borderRadius: '50%',
          bgcolor: config.bgColor,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          flexShrink: 0,
          border: `2px solid ${config.color}30`,
          zIndex: 1,
        }}
      >
        {getStatusIcon(event.status ?? 'UNKNOWN')}
      </Box>

      {/* Content */}
      <Box flex={1} minWidth={0}>
        <Box display="flex" alignItems="flex-start" justifyContent="space-between" flexWrap="wrap" gap={1} mb={0.5}>
          <Box display="flex" alignItems="center" gap={1} flexWrap="wrap">
            <Chip
              label={event.eventType.replace(/_/g, ' ')}
              size="small"
              sx={{
                bgcolor: config.bgColor,
                color: config.color,
                fontWeight: 700,
                fontSize: '0.7rem',
                height: 22,
              }}
            />
            <Tooltip title={event.integrityValid ? 'Hash integrity verified' : 'Integrity check failed'}>
              <Box>
                {event.integrityValid ? (
                  <VerifiedIcon sx={{ fontSize: 16, color: '#2E7D32', cursor: 'help' }} />
                ) : (
                  <GppBadIcon sx={{ fontSize: 16, color: '#C62828', cursor: 'help' }} />
                )}
              </Box>
            </Tooltip>
          </Box>
          <Box textAlign="right">
            <Typography variant="caption" color="text.secondary" display="block">
              {date}
            </Typography>
            <Typography variant="caption" sx={{ color: 'text.disabled', fontSize: '0.7rem' }}>
              {time}
            </Typography>
          </Box>
        </Box>

        <Typography variant="body2" fontWeight={500} gutterBottom>
          {event.action}
        </Typography>

        <Typography variant="body2" color="text.secondary" sx={{ mb: 1, lineHeight: 1.5 }}>
          {event.details}
        </Typography>

        <Grid container spacing={2}>
          <Grid item xs={12} sm={4}>
            <Typography variant="caption" color="text.disabled">Actor</Typography>
            <Typography variant="caption" display="block" fontWeight={500} sx={{ wordBreak: 'break-all' }}>
              {event.actor}
            </Typography>
          </Grid>
          {event.ipAddress && (
            <Grid item xs={12} sm={4}>
              <Typography variant="caption" color="text.disabled">IP Address</Typography>
              <Typography variant="caption" display="block" fontWeight={500}>
                {event.ipAddress}
              </Typography>
            </Grid>
          )}
          <Grid item xs={12} sm={4}>
            <Tooltip title={`Checksum: ${event.checksum}`}>
              <Box>
                <Typography variant="caption" color="text.disabled">Checksum</Typography>
                <Typography variant="caption" display="block" fontWeight={500} sx={{ fontFamily: 'monospace', fontSize: '0.65rem' }}>
                  {event.checksum.substring(0, 16)}…
                </Typography>
              </Box>
            </Tooltip>
          </Grid>
        </Grid>
      </Box>
    </Box>
  );
};

const AuditTrailPage: React.FC = () => {
  const { accountId } = useParams<{ accountId: string }>();
  const navigate = useNavigate();

  const { data: auditTrail, isLoading, error } = useQuery<AuditTrailResponse>({
    queryKey: ['auditTrail', accountId],
    queryFn: () => getAuditTrail(accountId!),
    enabled: Boolean(accountId),
    staleTime: 60_000,
  });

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

        {/* Header */}
        <Box
          sx={{
            background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
            borderRadius: 3,
            p: { xs: 3, sm: 4 },
            color: '#fff',
            mb: 3,
          }}
        >
          <Box display="flex" justifyContent="space-between" alignItems="center" flexWrap="wrap" gap={2}>
            <Box>
              <Typography variant="h5" fontWeight={700} gutterBottom>
                Audit Trail
              </Typography>
              <Typography variant="body2" sx={{ color: 'rgba(255,255,255,0.75)' }}>
                Account: {accountId}
              </Typography>
            </Box>
            <Box textAlign="right">
              {auditTrail && (
                <>
                  <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.65)', display: 'block' }}>
                    Total Events
                  </Typography>
                  <Typography variant="h4" fontWeight={700}>
                    {auditTrail.totalEvents}
                  </Typography>
                </>
              )}
            </Box>
          </Box>
        </Box>

        {/* Integrity Banner */}
        {auditTrail && (
          <Alert
            severity={auditTrail.integrityVerified ? 'success' : 'error'}
            icon={auditTrail.integrityVerified ? <VerifiedIcon /> : <GppBadIcon />}
            sx={{ borderRadius: 2, mb: 3 }}
          >
            <Typography variant="body2" fontWeight={600}>
              {auditTrail.integrityVerified
                ? 'Audit chain integrity verified — all event checksums are valid.'
                : 'Integrity verification failed — one or more events may have been tampered with.'}
            </Typography>
          </Alert>
        )}

        {error && (
          <Alert severity="error" sx={{ borderRadius: 2, mb: 3 }}>
            Failed to load audit trail. Please try again.
          </Alert>
        )}

        {isLoading ? (
          <Box>
            {[1, 2, 3, 4].map((n) => (
              <Box key={n} display="flex" gap={2} mb={3}>
                <Skeleton variant="circular" width={42} height={42} />
                <Box flex={1}>
                  <Skeleton variant="rounded" height={80} />
                </Box>
              </Box>
            ))}
          </Box>
        ) : auditTrail && auditTrail.events.length > 0 ? (
          <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
            <Box display="flex" justifyContent="space-between" alignItems="center" mb={2}>
              <Typography variant="h6" fontWeight={600}>
                Event Timeline
              </Typography>
              <Chip
                label={`${auditTrail.totalEvents} events`}
                size="small"
                color="primary"
                variant="outlined"
              />
            </Box>
            <Divider sx={{ mb: 3 }} />
            {auditTrail.events.map((event, index) => (
              <AuditEventRow
                key={event.auditId}
                event={event}
                isLast={index === auditTrail.events.length - 1}
              />
            ))}
          </Paper>
        ) : (
          !error && (
            <Paper elevation={1} sx={{ p: 5, borderRadius: 3, textAlign: 'center' }}>
              <InfoIcon sx={{ fontSize: 56, color: '#B0BEC5', mb: 2 }} />
              <Typography variant="h6" color="text.secondary" gutterBottom>
                No Audit Events Found
              </Typography>
              <Typography variant="body2" color="text.secondary">
                Audit events will appear here as actions are taken on this account.
              </Typography>
            </Paper>
          )
        )}
      </Box>
    </MainLayout>
  );
};

export default AuditTrailPage;
