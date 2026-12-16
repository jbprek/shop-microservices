import { createTheme } from '@mui/material/styles';

/** Material look, close to the Angular apps' azure theme. */
export const theme = createTheme({
  palette: {
    primary: { main: '#005cbb' },
    secondary: { main: '#5c5f71' },
    background: { default: '#f9f9ff' },
  },
  shape: { borderRadius: 12 },
  typography: {
    h1: { fontSize: '1.75rem', fontWeight: 500, margin: '8px 0 16px' },
    h2: { fontSize: '1.25rem', fontWeight: 500 },
  },
  components: {
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: { root: { textTransform: 'none', borderRadius: 20 } },
    },
    MuiCard: { defaultProps: { variant: 'outlined' } },
    MuiTextField: { defaultProps: { size: 'small' } },
  },
});
