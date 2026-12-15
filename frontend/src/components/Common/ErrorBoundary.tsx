import React, { Component, ErrorInfo, ReactNode } from 'react';
import {
  Box,
  Button,
  Container,
  Paper,
  Typography,
} from '@mui/material';
import ErrorOutlineIcon from '@mui/icons-material/ErrorOutline';
import RefreshIcon from '@mui/icons-material/Refresh';

interface Props {
  children: ReactNode;
  fallback?: ReactNode;
}

interface State {
  hasError: boolean;
  error: Error | null;
  errorInfo: ErrorInfo | null;
}

class ErrorBoundary extends Component<Props, State> {
  constructor(props: Props) {
    super(props);
    this.state = { hasError: false, error: null, errorInfo: null };
  }

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error, errorInfo: null };
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('ErrorBoundary caught error:', error, errorInfo);
    this.setState({ errorInfo });
  }

  handleReset = () => {
    this.setState({ hasError: false, error: null, errorInfo: null });
  };

  handleReload = () => {
    window.location.reload();
  };

  render() {
    if (this.state.hasError) {
      if (this.props.fallback) {
        return this.props.fallback;
      }

      return (
        <Container maxWidth="sm" sx={{ py: 8 }}>
          <Paper elevation={2} sx={{ p: 6, textAlign: 'center' }}>
            <ErrorOutlineIcon
              sx={{ fontSize: 72, color: 'error.main', mb: 2 }}
            />
            <Typography variant="h4" fontWeight={700} gutterBottom color="text.primary">
              Something went wrong
            </Typography>
            <Typography variant="body1" color="text.secondary" sx={{ mb: 1 }}>
              An unexpected error occurred. Our team has been notified.
            </Typography>
            {import.meta.env.DEV && this.state.error && (
              <Box
                component="pre"
                sx={{
                  mt: 2,
                  mb: 3,
                  p: 2,
                  bgcolor: '#FFF3E0',
                  borderRadius: 2,
                  textAlign: 'left',
                  fontSize: '0.75rem',
                  overflow: 'auto',
                  maxHeight: 200,
                  color: 'error.dark',
                  border: '1px solid #FFCC80',
                }}
              >
                {this.state.error.message}
                {this.state.errorInfo?.componentStack}
              </Box>
            )}
            <Box display="flex" gap={2} justifyContent="center" mt={3}>
              <Button
                variant="outlined"
                startIcon={<RefreshIcon />}
                onClick={this.handleReset}
              >
                Try Again
              </Button>
              <Button
                variant="contained"
                startIcon={<RefreshIcon />}
                onClick={this.handleReload}
              >
                Reload Page
              </Button>
            </Box>
          </Paper>
        </Container>
      );
    }

    return this.props.children;
  }
}

export default ErrorBoundary;
