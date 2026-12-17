import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import CancelIcon from '@mui/icons-material/Cancel';
import SearchOffIcon from '@mui/icons-material/SearchOff';
import {
  Alert,
  Button,
  Card,
  CardContent,
  LinearProgress,
  Link,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableFooter,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import { useState } from 'react';
import { Link as RouterLink, useParams, useSearchParams } from 'react-router';

import { useCancelOrder, useOrder } from '../core/api';
import { dateTime, money, shortId } from '../core/format';
import { Spinner } from '../core/RequireRole';
import { Empty } from '../shell/Empty';
import { CANCELLABLE } from './status';
import { StatusChip } from './StatusChip';

/**
 * One of the customer's orders. A new order is PLACED until inventory has tried to reserve the stock; the page asks
 * again every 1.5 s until it is confirmed or rejected.
 */
export function OrderPage() {
  const { id = '' } = useParams();
  const [params] = useSearchParams();
  const order = useOrder(id);
  const cancel = useCancelOrder();
  const [confirming, setConfirming] = useState(false);
  const [reason, setReason] = useState('');

  const back = (
    <Button component={RouterLink} to="/orders" startIcon={<ArrowBackIcon />}>
      My orders
    </Button>
  );
  if (order.isPending) {
    return <Spinner />;
  }
  if (order.isError) {
    return (
      <>
        {back}
        <Empty icon={<SearchOffIcon />}>This order does not exist.</Empty>
      </>
    );
  }
  const o = order.data;

  return (
    <>
      {back}
      {params.get('placed') === 'true' && o.status !== 'REJECTED' && (
        <Alert severity="success" sx={{ my: 2 }}>
          Thank you! Your order has been placed.
        </Alert>
      )}
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mt: 1 }}>
        <Typography variant="h1" sx={{ m: 0 }}>
          Order {shortId(o.id)}
        </Typography>
        <StatusChip status={o.status} />
      </Stack>
      {o.status === 'PLACED' && <LinearProgress sx={{ mt: 2 }} />}
      {o.closingReason && (
        <Alert severity={o.status === 'REJECTED' ? 'error' : 'info'} sx={{ my: 2 }}>
          {o.closingReason}
        </Alert>
      )}

      <Card sx={{ mt: 2 }}>
        <CardContent>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Product</TableCell>
                <TableCell align="right">Quantity</TableCell>
                <TableCell align="right">Price</TableCell>
                <TableCell align="right">Amount</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {o.lines.map((line) => (
                <TableRow key={line.productId}>
                  <TableCell>
                    <Link
                      component={RouterLink}
                      to={`/products/${line.productId}`}
                      underline="hover"
                    >
                      {line.productName}
                    </Link>
                  </TableCell>
                  <TableCell align="right">{line.quantity}</TableCell>
                  <TableCell align="right">{money(line.unitPrice, o.currency)}</TableCell>
                  <TableCell align="right">{money(line.lineTotal, o.currency)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
            <TableFooter>
              <TableRow>
                <TableCell colSpan={3}>
                  <Typography variant="subtitle1">Total</Typography>
                </TableCell>
                <TableCell align="right">
                  <Typography variant="subtitle1">{money(o.total, o.currency)}</Typography>
                </TableCell>
              </TableRow>
            </TableFooter>
          </Table>
          <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
            Placed {dateTime(o.placedAt)}
            {o.closedAt && ` · closed ${dateTime(o.closedAt)}`}
          </Typography>
        </CardContent>
      </Card>

      {CANCELLABLE.has(o.status) && (
        <Card sx={{ mt: 2 }}>
          <CardContent>
            {!confirming ? (
              <Button
                variant="outlined"
                startIcon={<CancelIcon />}
                onClick={() => setConfirming(true)}
              >
                Cancel order
              </Button>
            ) : (
              <Stack spacing={2}>
                <TextField
                  label="Why are you cancelling? (optional)"
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                  slotProps={{ htmlInput: { maxLength: 200 } }}
                  fullWidth
                />
                <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end' }}>
                  <Button onClick={() => setConfirming(false)}>Keep the order</Button>
                  <Button
                    variant="contained"
                    color="error"
                    disabled={cancel.isPending}
                    onClick={() =>
                      cancel.mutate(
                        { id: o.id, reason: reason.trim() || null },
                        { onSuccess: () => setConfirming(false) },
                      )
                    }
                  >
                    Cancel order
                  </Button>
                </Stack>
              </Stack>
            )}
          </CardContent>
        </Card>
      )}
    </>
  );
}
