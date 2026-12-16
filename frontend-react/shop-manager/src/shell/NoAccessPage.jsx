import LockIcon from '@mui/icons-material/Lock';
import { Button, Typography } from '@mui/material';

import { useSession } from '../core/session';
import { Empty } from './Empty';

export function NoAccessPage() {
  const session = useSession();
  return (
    <Empty icon={<LockIcon />} title="No access">
      <Typography>
        You are signed in as <strong>{session.username}</strong>, but this app is for staff with the{' '}
        <strong>manager</strong> role.
      </Typography>
      <Button variant="contained" onClick={session.logout}>
        Sign in as someone else
      </Button>
    </Empty>
  );
}
