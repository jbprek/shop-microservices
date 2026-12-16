import { Chip } from '@mui/material';

import { STATUS_COLOR, STATUS_LABEL } from './status';

/**
 * @param {{ status: import('../core/models').OrderStatus }} props
 */
export function StatusChip({ status }) {
  return <Chip size="small" label={STATUS_LABEL[status]} color={STATUS_COLOR[status]} />;
}
