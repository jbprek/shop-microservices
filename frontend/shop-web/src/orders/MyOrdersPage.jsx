import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import {
  Button,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import { Link as RouterLink, useNavigate } from 'react-router';

import { useMyOrders } from '../core/api';
import { dateTime, money, shortId } from '../core/format';
import { Spinner } from '../core/RequireRole';
import { Empty } from '../shell/Empty';
import { itemsOf } from './status';
import { StatusChip } from './StatusChip';

export function MyOrdersPage() {
  const orders = useMyOrders();
  const navigate = useNavigate();

  return (
    <>
      <Typography variant="h1">My orders</Typography>
      {orders.isPending ? (
        <Spinner />
      ) : !orders.data?.length ? (
        <Empty icon={<ReceiptLongIcon />}>
          <Typography>You have not ordered anything yet.</Typography>
          <Button variant="contained" component={RouterLink} to="/">
            Start shopping
          </Button>
        </Empty>
      ) : (
        <TableContainer component={Paper} variant="outlined">
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Date</TableCell>
                <TableCell>Order</TableCell>
                <TableCell>Items</TableCell>
                <TableCell align="right">Total</TableCell>
                <TableCell>Status</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {orders.data.map((order) => (
                <TableRow
                  key={order.id}
                  hover
                  sx={{ cursor: 'pointer' }}
                  onClick={() => void navigate(`/orders/${order.id}`)}
                >
                  <TableCell>{dateTime(order.placedAt)}</TableCell>
                  <TableCell sx={{ fontFamily: 'monospace' }}>{shortId(order.id)}</TableCell>
                  <TableCell>{itemsOf(order)}</TableCell>
                  <TableCell align="right">{money(order.total, order.currency)}</TableCell>
                  <TableCell>
                    <StatusChip status={order.status} />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
    </>
  );
}
