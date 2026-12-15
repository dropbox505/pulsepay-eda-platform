import { createTheme, alpha } from '@mui/material/styles';

declare module '@mui/material/styles' {
  interface Palette {
    banking: {
      deepBlue: string;
      lightBlue: string;
      success: string;
      warning: string;
      danger: string;
      goldAccent: string;
    };
  }
  interface PaletteOptions {
    banking?: {
      deepBlue?: string;
      lightBlue?: string;
      success?: string;
      warning?: string;
      danger?: string;
      goldAccent?: string;
    };
  }
}

const theme = createTheme({
  palette: {
    primary: {
      main: '#1A237E',
      light: '#534bae',
      dark: '#000051',
      contrastText: '#ffffff',
    },
    secondary: {
      main: '#2E7D32',
      light: '#60ad5e',
      dark: '#005005',
      contrastText: '#ffffff',
    },
    background: {
      default: '#F4F6F9',
      paper: '#FFFFFF',
    },
    error: {
      main: '#C62828',
      light: '#ff5f52',
      dark: '#8e0000',
    },
    warning: {
      main: '#EF6C00',
      light: '#ff9d3f',
      dark: '#b53d00',
    },
    success: {
      main: '#2E7D32',
      light: '#60ad5e',
      dark: '#005005',
    },
    info: {
      main: '#0277BD',
      light: '#58a5f0',
      dark: '#004c8c',
    },
    banking: {
      deepBlue: '#1A237E',
      lightBlue: '#1565C0',
      success: '#2E7D32',
      warning: '#EF6C00',
      danger: '#C62828',
      goldAccent: '#F9A825',
    },
    text: {
      primary: '#1C2033',
      secondary: '#5A6478',
    },
    divider: '#E0E4EC',
  },
  typography: {
    fontFamily: '"Inter", "Roboto", "Helvetica Neue", Arial, sans-serif',
    h1: {
      fontWeight: 700,
      fontSize: '2.5rem',
      letterSpacing: '-0.02em',
    },
    h2: {
      fontWeight: 700,
      fontSize: '2rem',
      letterSpacing: '-0.01em',
    },
    h3: {
      fontWeight: 600,
      fontSize: '1.75rem',
    },
    h4: {
      fontWeight: 600,
      fontSize: '1.5rem',
    },
    h5: {
      fontWeight: 600,
      fontSize: '1.25rem',
    },
    h6: {
      fontWeight: 600,
      fontSize: '1.1rem',
    },
    subtitle1: {
      fontWeight: 500,
      fontSize: '1rem',
    },
    subtitle2: {
      fontWeight: 500,
      fontSize: '0.875rem',
    },
    body1: {
      fontSize: '1rem',
      lineHeight: 1.6,
    },
    body2: {
      fontSize: '0.875rem',
      lineHeight: 1.5,
    },
    button: {
      fontWeight: 600,
      letterSpacing: '0.02em',
      textTransform: 'none',
    },
    caption: {
      fontSize: '0.75rem',
    },
    overline: {
      fontWeight: 600,
      letterSpacing: '0.08em',
      textTransform: 'uppercase',
    },
  },
  shape: {
    borderRadius: 12,
  },
  shadows: [
    'none',
    '0px 1px 3px rgba(0,0,0,0.08)',
    '0px 2px 6px rgba(0,0,0,0.10)',
    '0px 4px 12px rgba(0,0,0,0.12)',
    '0px 6px 16px rgba(0,0,0,0.14)',
    '0px 8px 20px rgba(0,0,0,0.16)',
    '0px 10px 24px rgba(0,0,0,0.18)',
    '0px 12px 28px rgba(0,0,0,0.20)',
    '0px 14px 32px rgba(0,0,0,0.22)',
    '0px 16px 36px rgba(0,0,0,0.24)',
    '0px 18px 40px rgba(0,0,0,0.26)',
    '0px 20px 44px rgba(0,0,0,0.28)',
    '0px 22px 48px rgba(0,0,0,0.30)',
    '0px 24px 52px rgba(0,0,0,0.32)',
    '0px 26px 56px rgba(0,0,0,0.34)',
    '0px 28px 60px rgba(0,0,0,0.36)',
    '0px 30px 64px rgba(0,0,0,0.38)',
    '0px 32px 68px rgba(0,0,0,0.40)',
    '0px 34px 72px rgba(0,0,0,0.42)',
    '0px 36px 76px rgba(0,0,0,0.44)',
    '0px 38px 80px rgba(0,0,0,0.46)',
    '0px 40px 84px rgba(0,0,0,0.48)',
    '0px 42px 88px rgba(0,0,0,0.50)',
    '0px 44px 92px rgba(0,0,0,0.52)',
    '0px 46px 96px rgba(0,0,0,0.54)',
  ],
  components: {
    MuiButton: {
      styleOverrides: {
        root: {
          borderRadius: 8,
          padding: '10px 24px',
          fontSize: '0.9375rem',
          fontWeight: 600,
          transition: 'all 0.2s ease',
        },
        contained: {
          boxShadow: '0 2px 8px rgba(26, 35, 126, 0.3)',
          '&:hover': {
            boxShadow: '0 4px 16px rgba(26, 35, 126, 0.4)',
            transform: 'translateY(-1px)',
          },
          '&:active': {
            transform: 'translateY(0)',
            boxShadow: '0 2px 8px rgba(26, 35, 126, 0.3)',
          },
        },
        outlined: {
          borderWidth: '1.5px',
          '&:hover': {
            borderWidth: '1.5px',
          },
        },
      },
    },
    MuiTextField: {
      styleOverrides: {
        root: {
          '& .MuiOutlinedInput-root': {
            borderRadius: 8,
            transition: 'all 0.2s ease',
            '&:hover .MuiOutlinedInput-notchedOutline': {
              borderColor: '#1A237E',
            },
            '&.Mui-focused .MuiOutlinedInput-notchedOutline': {
              borderWidth: '2px',
            },
          },
        },
      },
    },
    MuiCard: {
      styleOverrides: {
        root: {
          borderRadius: 16,
          boxShadow: '0 2px 12px rgba(0,0,0,0.08)',
          border: '1px solid #E8EBF0',
          transition: 'box-shadow 0.2s ease',
          '&:hover': {
            boxShadow: '0 4px 20px rgba(0,0,0,0.12)',
          },
        },
      },
    },
    MuiPaper: {
      styleOverrides: {
        root: {
          borderRadius: 16,
        },
        elevation1: {
          boxShadow: '0 2px 12px rgba(0,0,0,0.08)',
        },
        elevation2: {
          boxShadow: '0 4px 16px rgba(0,0,0,0.10)',
        },
        elevation3: {
          boxShadow: '0 6px 24px rgba(0,0,0,0.12)',
        },
      },
    },
    MuiChip: {
      styleOverrides: {
        root: {
          borderRadius: 6,
          fontWeight: 600,
          fontSize: '0.75rem',
        },
      },
    },
    MuiAppBar: {
      styleOverrides: {
        root: {
          boxShadow: '0 1px 8px rgba(0,0,0,0.12)',
        },
      },
    },
    MuiDrawer: {
      styleOverrides: {
        paper: {
          borderRight: '1px solid #E8EBF0',
          boxShadow: '2px 0 12px rgba(0,0,0,0.06)',
        },
      },
    },
    MuiListItemButton: {
      styleOverrides: {
        root: {
          borderRadius: 8,
          margin: '2px 8px',
          '&.Mui-selected': {
            backgroundColor: alpha('#1A237E', 0.08),
            color: '#1A237E',
            '&:hover': {
              backgroundColor: alpha('#1A237E', 0.12),
            },
            '& .MuiListItemIcon-root': {
              color: '#1A237E',
            },
          },
          '&:hover': {
            backgroundColor: alpha('#1A237E', 0.05),
          },
        },
      },
    },
    MuiStepIcon: {
      styleOverrides: {
        root: {
          '&.Mui-completed': {
            color: '#2E7D32',
          },
          '&.Mui-active': {
            color: '#1A237E',
          },
        },
      },
    },
    MuiAlert: {
      styleOverrides: {
        root: {
          borderRadius: 10,
        },
      },
    },
    MuiTooltip: {
      styleOverrides: {
        tooltip: {
          borderRadius: 6,
          fontSize: '0.8rem',
        },
      },
    },
    MuiTableHead: {
      styleOverrides: {
        root: {
          '& .MuiTableCell-head': {
            backgroundColor: '#F4F6F9',
            fontWeight: 600,
            color: '#5A6478',
            fontSize: '0.8125rem',
            textTransform: 'uppercase',
            letterSpacing: '0.05em',
          },
        },
      },
    },
    MuiTableRow: {
      styleOverrides: {
        root: {
          '&:hover': {
            backgroundColor: alpha('#1A237E', 0.03),
          },
        },
      },
    },
  },
});

export default theme;
