import { Box, CircularProgress } from '@mui/material';
import { useEffect } from 'react';
import { Navigate, useLocation } from 'react-router';

import { useSession } from './session';

/**
 * Shows its children only to users with the role. Visitors go to the login page and come back; signed-in users
 * without the role see "No access". This only shapes the UI: the API checks every call itself.
 *
 * @param {{ role: import('./roles').Role, children: import('react').ReactNode }} props
 */
export function RequireRole({ role, children }) {
  const session = useSession();
  const location = useLocation();
  const mustSignIn = !session.loading && !session.authenticated;

  useEffect(() => {
    if (mustSignIn) {
      session.login(location.pathname + location.search);
    }
    // Only when the answer changes; session is a new object on every render
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [mustSignIn]);

  if (session.loading || mustSignIn) {
    return <Spinner />;
  }
  if (!session.hasRole(role)) {
    return <Navigate to="/no-access" replace />;
  }
  return <>{children}</>;
}

export function Spinner() {
  return (
    <Box sx={{ display: 'flex', justifyContent: 'center', p: 6 }}>
      <CircularProgress />
    </Box>
  );
}
