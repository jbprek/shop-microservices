import CancelIcon from '@mui/icons-material/Cancel';
import CloseIcon from '@mui/icons-material/Close';
import DoneAllIcon from '@mui/icons-material/DoneAll';
import {
  Box,
  Button,
  Divider,
  IconButton,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import { useState } from 'react';

import { useCancelOrder, useCompleteOrder } from '../core/api';
import { dateTime, money, shortId } from '../core/format';
import { useNotify } from '../core/notifications';
import { ConfirmDialog } from '../shell/ConfirmDialog';
import { STATUS_HINT } from './status';
import { StatusChip } from './StatusChip';

/**
 * One order with its lines, and what a manager can do with it.
 *
 * @param {{ order: import('../core/models').Order, onClose: () => void }} props
 */
export function OrderDetail({ order, onClose }) {
  const complete = useCompleteOrder();
  const cancel = useCancelOrder();
  const notify = useNotify();
  const [confirmingComplete, setConfirmingComplete] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [reason, setReason] = useState('');
  const busy = complete.isPending || cancel.isPending;

  const label = (term, value) => (
    <>
      <Typography color="text.secondary">{term}</Typography>
      <Box>{value}</Box>
    </>
  );

  return (
    <Box sx={{ p: 2.5, width: { xs: '100vw', sm: 420 } }}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'start' }}>
        <Box>
          <Typography variant="h2">Order {shortId(order.id)}</Typography>
          <Typography variant="caption" color="text.secondary" sx={{ fontFamily: 'monospace' }}>
            {order.id}
          </Typography>
        </Box>
        <IconButton aria-label="Close" onClick={onClose}>
          <CloseIcon />
        </IconButton>
      </Stack>

      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', my: 2 }}>
        <StatusChip status={order.status} />
        <Typography variant="body2" color="text.secondary">
          {STATUS_HINT[order.status]}
        </Typography>
      </Stack>

      <Box sx={{ display: 'grid', gridTemplateColumns: '90px 1fr', gap: 1, mb: 2 }}>
        {label(
          'Customer',
          <>
            {order.customerName ?? '(name not recorded)'}
            <Typography
              variant="caption"
              color="text.secondary"
              component="div"
              sx={{ fontFamily: 'monospace' }}
            >
              {order.customerId}
            </Typography>
          </>,
        )}
        {label('Placed', dateTime(order.placedAt))}
        {order.closedAt && label('Closed', dateTime(order.closedAt))}
        {order.closingReason && label('Reason', order.closingReason)}
      </Box>

      <Divider />
      <Table size="small">
        <TableBody>
          {order.lines.map((line) => (
            <TableRow key={line.productId}>
              <TableCell sx={{ pl: 0 }}>
                {line.productName}
                <Typography variant="body2" color="text.secondary">
                  {line.quantity} × {money(line.unitPrice, order.currency)}
                </Typography>
              </TableCell>
              <TableCell align="right" sx={{ pr: 0 }}>
                {money(line.lineTotal, order.currency)}
              </TableCell>
            </TableRow>
          ))}
          <TableRow>
            <TableCell sx={{ pl: 0, borderBottom: 0 }}>
              <Typography variant="subtitle1">Total</Typography>
            </TableCell>
            <TableCell align="right" sx={{ pr: 0, borderBottom: 0 }}>
              <Typography variant="subtitle1">{money(order.total, order.currency)}</Typography>
            </TableCell>
          </TableRow>
        </TableBody>
      </Table>

      {(order.status === 'CONFIRMED' || order.status === 'PLACED') && (
        <>
          <Divider />
          <Stack spacing={1.5} sx={{ mt: 2 }}>
            {order.status === 'CONFIRMED' && (
              <Button
                variant="contained"
                startIcon={<DoneAllIcon />}
                disabled={busy}
                onClick={() => setConfirmingComplete(true)}
              >
                Mark as completed
              </Button>
            )}
            {!cancelling ? (
              <Button
                variant="outlined"
                startIcon={<CancelIcon />}
                disabled={busy}
                onClick={() => setCancelling(true)}
              >
                Cancel order
              </Button>
            ) : (
              <>
                <TextField
                  label="Reason for the customer"
                  autoFocus
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                  slotProps={{ htmlInput: { maxLength: 200 } }}
                />
                <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end' }}>
                  <Button onClick={() => setCancelling(false)}>Back</Button>
                  <Button
                    variant="contained"
                    color="error"
                    disabled={busy || !reason.trim()}
                    onClick={() =>
                      cancel.mutate(
                        { id: order.id, reason: reason.trim() },
                        {
                          onSuccess: () => {
                            setCancelling(false);
                            setReason('');
                            notify({
                              message: `Order ${shortId(order.id)} cancelled`,
                              severity: 'success',
                            });
                          },
                        },
                      )
                    }
                  >
                    Cancel order
                  </Button>
                </Stack>
              </>
            )}
          </Stack>
        </>
      )}

      <ConfirmDialog
        open={confirmingComplete}
        title="Complete order?"
        message="Confirms that the order has been delivered to the customer. This cannot be undone."
        confirm="Complete"
        busy={complete.isPending}
        onClose={() => setConfirmingComplete(false)}
        onConfirm={() =>
          complete.mutate(order.id, {
            onSuccess: () => {
              setConfirmingComplete(false);
              notify({ message: `Order ${shortId(order.id)} completed`, severity: 'success' });
            },
          })
        }
      />
    </Box>
  );
}
