import { Chip } from '@mui/material';

import { STATUS_LABEL } from './status';

const COLOR = {
  PLACED: 'warning',
  CONFIRMED: 'info',
  COMPLETED: 'success',
  REJECTED: 'error',
  CANCELLED: 'default',
};

/** @param {{ status: import('../core/models').OrderStatus }} props */
export function StatusChip({ status }) {
  return <Chip size="small" label={STATUS_LABEL[status]} color={COLOR[status]} />;
}
