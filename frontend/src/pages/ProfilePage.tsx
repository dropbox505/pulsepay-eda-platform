import React, { useState } from 'react';
import {
  Alert,
  Avatar,
  Box,
  Button,
  Chip,
  CircularProgress,
  Divider,
  Grid,
  Paper,
  Skeleton,
  TextField,
  Typography,
} from '@mui/material';
import EditIcon from '@mui/icons-material/Edit';
import SaveIcon from '@mui/icons-material/Save';
import CancelIcon from '@mui/icons-material/Cancel';
import VerifiedIcon from '@mui/icons-material/Verified';
import PhoneIcon from '@mui/icons-material/Phone';
import EmailIcon from '@mui/icons-material/Email';
import PersonIcon from '@mui/icons-material/Person';
import LockIcon from '@mui/icons-material/Lock';
import AccessTimeIcon from '@mui/icons-material/AccessTime';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import MainLayout from '../components/Layout/MainLayout';
import { getUserProfile, updateUserProfile } from '../api/userApi';
import type { UserProfileResponse } from '../types';

const editSchema = z.object({
  firstName: z.string().min(2, 'Min 2 characters').max(100),
  lastName: z.string().min(2, 'Min 2 characters').max(100),
});
type EditForm = z.infer<typeof editSchema>;

function formatDate(d?: string): string {
  if (!d) return 'Never';
  return new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(d));
}

const InfoRow: React.FC<{ icon: React.ReactNode; label: string; value: string; verified?: boolean }> = ({ icon, label, value, verified }) => (
  <Box display="flex" alignItems="center" gap={2} py={1.5} sx={{ borderBottom: '1px solid #F0F2F5', '&:last-child': { borderBottom: 'none' } }}>
    <Box sx={{ color: 'primary.main', display: 'flex' }}>{icon}</Box>
    <Box flex={1}>
      <Typography variant="caption" color="text.secondary" display="block">{label}</Typography>
      <Typography variant="body2" fontWeight={500}>{value}</Typography>
    </Box>
    {verified !== undefined && (
      <Chip
        icon={verified ? <VerifiedIcon fontSize="small" /> : undefined}
        label={verified ? 'Verified' : 'Unverified'}
        color={verified ? 'success' : 'warning'}
        size="small"
        variant="outlined"
      />
    )}
  </Box>
);

const ProfilePage: React.FC = () => {
  const [editing, setEditing] = useState(false);
  const [successMsg, setSuccessMsg] = useState('');
  const navigate = useNavigate();
  const qc = useQueryClient();

  const { data: profile, isLoading } = useQuery<UserProfileResponse>({
    queryKey: ['userProfile'],
    queryFn: getUserProfile,
    staleTime: 60_000,
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<EditForm>({
    resolver: zodResolver(editSchema),
    values: profile ? { firstName: profile.firstName, lastName: profile.lastName } : undefined,
  });

  const updateMutation = useMutation({
    mutationFn: updateUserProfile,
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['userProfile'] });
      setEditing(false);
      setSuccessMsg('Profile updated successfully.');
      setTimeout(() => setSuccessMsg(''), 4000);
    },
  });

  const onSubmit = (data: EditForm) => updateMutation.mutate(data);

  const initials = profile
    ? `${profile.firstName[0]}${profile.lastName[0]}`.toUpperCase()
    : 'U';

  return (
    <MainLayout>
      <Box maxWidth={900} mx="auto">
        <Box display="flex" alignItems="center" justifyContent="space-between" mb={3}>
          <Box>
            <Typography variant="h5" fontWeight={700}>My Profile</Typography>
            <Typography variant="body2" color="text.secondary">Manage your personal information</Typography>
          </Box>
          <Button
            variant="outlined"
            startIcon={<LockIcon />}
            onClick={() => navigate('/settings/security')}
          >
            Security Settings
          </Button>
        </Box>

        {successMsg && (
          <Alert severity="success" sx={{ mb: 3, borderRadius: 2 }} onClose={() => setSuccessMsg('')}>
            {successMsg}
          </Alert>
        )}

        <Grid container spacing={3}>
          {/* Left — Avatar + Status */}
          <Grid item xs={12} md={4}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3, textAlign: 'center' }}>
              {isLoading ? (
                <>
                  <Skeleton variant="circular" width={96} height={96} sx={{ mx: 'auto', mb: 2 }} />
                  <Skeleton width="60%" sx={{ mx: 'auto', mb: 1 }} />
                  <Skeleton width="40%" sx={{ mx: 'auto' }} />
                </>
              ) : (
                <>
                  <Avatar
                    sx={{
                      width: 96, height: 96, mx: 'auto', mb: 2,
                      bgcolor: '#1A237E', fontSize: '2rem', fontWeight: 700,
                    }}
                  >
                    {initials}
                  </Avatar>
                  <Typography variant="h6" fontWeight={700}>{profile?.fullName}</Typography>
                  <Typography variant="body2" color="text.secondary" mb={2}>{profile?.email}</Typography>
                  <Chip
                    label={profile?.status ?? 'ACTIVE'}
                    color={profile?.status === 'ACTIVE' ? 'success' : 'warning'}
                    size="small"
                    sx={{ mb: 2 }}
                  />
                  <Divider sx={{ my: 2 }} />
                  <Box display="flex" alignItems="center" gap={1} justifyContent="center" color="text.secondary">
                    <AccessTimeIcon fontSize="small" />
                    <Typography variant="caption">Last login: {formatDate(profile?.lastLoginAt)}</Typography>
                  </Box>
                  <Typography variant="caption" color="text.secondary" display="block" mt={1}>
                    Member since {formatDate(profile?.createdAt)}
                  </Typography>
                </>
              )}
            </Paper>
          </Grid>

          {/* Right — Profile Info */}
          <Grid item xs={12} md={8}>
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3 }}>
              <Box display="flex" justifyContent="space-between" alignItems="center" mb={2}>
                <Typography variant="h6" fontWeight={600}>Personal Information</Typography>
                {!editing ? (
                  <Button startIcon={<EditIcon />} variant="outlined" size="small" onClick={() => setEditing(true)}>
                    Edit
                  </Button>
                ) : (
                  <Box display="flex" gap={1}>
                    <Button
                      startIcon={<CancelIcon />}
                      variant="outlined"
                      size="small"
                      color="inherit"
                      onClick={() => { setEditing(false); reset(); }}
                    >
                      Cancel
                    </Button>
                    <Button
                      startIcon={updateMutation.isPending ? <CircularProgress size={14} color="inherit" /> : <SaveIcon />}
                      variant="contained"
                      size="small"
                      onClick={handleSubmit(onSubmit)}
                      disabled={updateMutation.isPending}
                    >
                      Save
                    </Button>
                  </Box>
                )}
              </Box>

              {updateMutation.isError && (
                <Alert severity="error" sx={{ mb: 2, borderRadius: 2 }}>
                  {(updateMutation.error as Error).message}
                </Alert>
              )}

              {editing ? (
                <Grid container spacing={2}>
                  <Grid item xs={12} sm={6}>
                    <TextField
                      {...register('firstName')}
                      label="First Name"
                      fullWidth
                      error={Boolean(errors.firstName)}
                      helperText={errors.firstName?.message}
                    />
                  </Grid>
                  <Grid item xs={12} sm={6}>
                    <TextField
                      {...register('lastName')}
                      label="Last Name"
                      fullWidth
                      error={Boolean(errors.lastName)}
                      helperText={errors.lastName?.message}
                    />
                  </Grid>
                </Grid>
              ) : isLoading ? (
                [1, 2, 3, 4].map((n) => <Skeleton key={n} height={56} sx={{ mb: 1 }} />)
              ) : (
                <Box>
                  <InfoRow icon={<PersonIcon />} label="Full Name" value={profile?.fullName ?? ''} />
                  <InfoRow icon={<EmailIcon />} label="Email Address" value={profile?.email ?? ''} verified={profile?.emailVerified} />
                  <InfoRow icon={<PhoneIcon />} label="Phone Number" value={profile?.phoneNumber ?? ''} verified={profile?.phoneVerified} />
                </Box>
              )}
            </Paper>

            {/* Account Security Card */}
            <Paper elevation={1} sx={{ p: 3, borderRadius: 3, mt: 3 }}>
              <Typography variant="h6" fontWeight={600} gutterBottom>Account Security</Typography>
              <Box display="flex" justifyContent="space-between" alignItems="center" py={1.5} sx={{ borderBottom: '1px solid #F0F2F5' }}>
                <Box>
                  <Typography variant="body2" fontWeight={500}>Password</Typography>
                  <Typography variant="caption" color="text.secondary">Last changed: Never</Typography>
                </Box>
                <Button size="small" variant="outlined" onClick={() => navigate('/settings/security')}>
                  Change
                </Button>
              </Box>
              <Box display="flex" justifyContent="space-between" alignItems="center" py={1.5}>
                <Box>
                  <Typography variant="body2" fontWeight={500}>Two-Factor Authentication</Typography>
                  <Typography variant="caption" color="text.secondary">OTP via SMS is active</Typography>
                </Box>
                <Chip label="Active" color="success" size="small" variant="outlined" />
              </Box>
            </Paper>
          </Grid>
        </Grid>
      </Box>
    </MainLayout>
  );
};

export default ProfilePage;
