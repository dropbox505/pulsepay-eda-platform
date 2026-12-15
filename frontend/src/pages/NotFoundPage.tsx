import React from 'react';
import { Box, Button, Container, Typography } from '@mui/material';
import ErrorOutlineIcon from '@mui/icons-material/ErrorOutline';
import { useNavigate } from 'react-router-dom';
import { useSelector } from 'react-redux';
import type { RootState } from '../store';

const NotFoundPage: React.FC = () => {
  const navigate = useNavigate();
  const isAuthenticated = useSelector((state: RootState) => state.auth.isAuthenticated);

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
      <Container maxWidth="sm" sx={{ textAlign: 'center' }}>
        <Box
          sx={{
            display: 'inline-flex',
            alignItems: 'center',
            justifyContent: 'center',
            width: 96,
            height: 96,
            borderRadius: '50%',
            bgcolor: 'rgba(255,255,255,0.15)',
            backdropFilter: 'blur(10px)',
            mb: 3,
          }}
        >
          <ErrorOutlineIcon sx={{ fontSize: 52, color: '#fff' }} />
        </Box>

        <Typography
          variant="h1"
          fontWeight={800}
          sx={{ color: '#fff', fontSize: { xs: '5rem', sm: '7rem' }, lineHeight: 1 }}
        >
          404
        </Typography>

        <Typography variant="h5" fontWeight={600} sx={{ color: '#fff', mt: 1, mb: 1 }}>
          Page Not Found
        </Typography>

        <Typography
          variant="body1"
          sx={{ color: 'rgba(255,255,255,0.75)', mb: 4, maxWidth: 380, mx: 'auto' }}
        >
          The page you're looking for doesn't exist or has been moved.
        </Typography>

        <Box display="flex" gap={2} justifyContent="center" flexWrap="wrap">
          <Button
            variant="contained"
            size="large"
            onClick={() => navigate(isAuthenticated ? '/dashboard' : '/login')}
            sx={{
              bgcolor: '#fff',
              color: 'primary.main',
              fontWeight: 700,
              px: 4,
              '&:hover': { bgcolor: 'rgba(255,255,255,0.9)' },
            }}
          >
            {isAuthenticated ? 'Go to Dashboard' : 'Go to Login'}
          </Button>
          <Button
            variant="outlined"
            size="large"
            onClick={() => navigate(-1)}
            sx={{
              borderColor: 'rgba(255,255,255,0.6)',
              color: '#fff',
              fontWeight: 600,
              px: 4,
              '&:hover': { borderColor: '#fff', bgcolor: 'rgba(255,255,255,0.08)' },
            }}
          >
            Go Back
          </Button>
        </Box>
      </Container>
    </Box>
  );
};

export default NotFoundPage;
