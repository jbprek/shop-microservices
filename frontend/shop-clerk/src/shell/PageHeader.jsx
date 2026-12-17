import { Stack, Typography } from '@mui/material';

/**
 * @param {{ title: string, children?: import('react').ReactNode }} props actions on the right
 */
export function PageHeader({ title, children }) {
  return (
    <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 2, flexWrap: 'wrap' }}>
      <Typography variant="h1" sx={{ m: 0, flex: 1 }}>
        {title}
      </Typography>
      {children}
    </Stack>
  );
}
