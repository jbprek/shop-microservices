import { Box, Typography } from '@mui/material';

/**
 * A centred message for empty lists, missing things and errors.
 *
 * @param {{ icon: import('react').ReactNode, title?: string, children?: import('react').ReactNode }} props
 */
export function Empty({ icon, title, children }) {
  return (
    <Box
      sx={{
        textAlign: 'center',
        py: 6,
        color: 'text.secondary',
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        gap: 2,
        '& > svg': { fontSize: 56 },
      }}
    >
      {icon}
      {title && (
        <Typography variant="h1" color="text.primary">
          {title}
        </Typography>
      )}
      {children}
    </Box>
  );
}
