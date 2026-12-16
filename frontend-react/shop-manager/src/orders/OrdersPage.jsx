import RefreshIcon from '@mui/icons-material/Refresh';
import SearchIcon from '@mui/icons-material/Search';
import {
  Button,
  Drawer,
  InputAdornment,
  LinearProgress,
  MenuItem,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  TextField,
} from '@mui/material';
import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';

import { ORDER_PAGE_SIZES, ORDER_STATUSES, useOrder, useOrderSearch } from '../core/api';
import { dateTime, money, shortId } from '../core/format';
import { PageHeader } from '../shell/PageHeader';
import { OrderDetail } from './OrderDetail';
import { queryOf } from './query';
import { STATUS_LABEL } from './status';
import { StatusChip } from './StatusChip';

const SEARCH_DELAY_MS = 300;

/** All customers' orders, newest first, with filters and a detail panel. Everything is in the URL. */
export function OrdersPage() {
  const [params, setParams] = useSearchParams();
  const query = queryOf(params);
  const selectedId = params.get('selected');
  const orders = useOrderSearch(query);
  const fromList = orders.data?.content.find((order) => order.id === selectedId);
  const selected = useOrder(selectedId, fromList);
  const [customer, setCustomer] = useState(query.customer ?? '');

  const change = (next) =>
    setParams((current) => {
      const merged = new URLSearchParams(current);
      Object.entries(next).forEach(([name, value]) =>
        value === null ? merged.delete(name) : merged.set(name, value),
      );
      return merged;
    });

  // Search as the manager types, once they pause
  useEffect(() => {
    const value = customer.trim() || null;
    if (value === (query.customer ?? null)) {
      return;
    }
    const timer = setTimeout(() => change({ customer: value, page: null }), SEARCH_DELAY_MS);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [customer]);

  return (
    <>
      <PageHeader title="Orders">
        <Button
          variant="outlined"
          startIcon={<RefreshIcon />}
          onClick={() => void orders.refetch()}
        >
          Refresh
        </Button>
      </PageHeader>
      <Stack direction="row" spacing={2} sx={{ mb: 2, flexWrap: 'wrap' }}>
        <TextField
          select
          label="Status"
          value={query.status ?? ''}
          onChange={(event) => change({ status: event.target.value || null, page: null })}
          sx={{ minWidth: 180 }}
        >
          <MenuItem value="">Any status</MenuItem>
          {ORDER_STATUSES.map((status) => (
            <MenuItem key={status} value={status}>
              {STATUS_LABEL[status]}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          label="Customer"
          placeholder="Part of the name"
          value={customer}
          onChange={(event) => setCustomer(event.target.value)}
          slotProps={{
            input: {
              startAdornment: (
                <InputAdornment position="start">
                  <SearchIcon />
                </InputAdornment>
              ),
            },
          }}
        />
      </Stack>

      <TableContainer component={Paper} variant="outlined">
        {orders.isFetching && <LinearProgress />}
        <Table stickyHeader>
          <TableHead>
            <TableRow>
              <TableCell>Placed</TableCell>
              <TableCell>Order</TableCell>
              <TableCell>Customer</TableCell>
              <TableCell align="right">Items</TableCell>
              <TableCell align="right">Total</TableCell>
              <TableCell>Status</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {orders.data?.content.map((order) => (
              <TableRow
                key={order.id}
                hover
                selected={order.id === selectedId}
                sx={{ cursor: 'pointer' }}
                onClick={() => change({ selected: order.id })}
              >
                <TableCell>{dateTime(order.placedAt, 'short')}</TableCell>
                <TableCell sx={{ fontFamily: 'monospace' }}>{shortId(order.id)}</TableCell>
                <TableCell>{order.customerName ?? '–'}</TableCell>
                <TableCell align="right">
                  {order.lines.reduce((sum, line) => sum + line.quantity, 0)}
                </TableCell>
                <TableCell align="right">{money(order.total, order.currency)}</TableCell>
                <TableCell>
                  <StatusChip status={order.status} />
                </TableCell>
              </TableRow>
            ))}
            {orders.data?.content.length === 0 && (
              <TableRow>
                <TableCell colSpan={6} sx={{ color: 'text.secondary' }}>
                  No orders match.
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
        {orders.data && (
          <TablePagination
            component="div"
            count={orders.data.totalElements}
            page={orders.data.page}
            rowsPerPage={orders.data.size}
            rowsPerPageOptions={ORDER_PAGE_SIZES}
            onPageChange={(_, next) => change({ page: next ? String(next) : null })}
            onRowsPerPageChange={(event) =>
              change({
                page: null,
                size:
                  Number(event.target.value) === ORDER_PAGE_SIZES[0] ? null : event.target.value,
              })
            }
          />
        )}
      </TableContainer>

      <Drawer
        anchor="right"
        open={selectedId !== null && selected.data !== undefined}
        onClose={() => change({ selected: null })}
      >
        {selected.data && (
          <OrderDetail order={selected.data} onClose={() => change({ selected: null })} />
        )}
      </Drawer>
    </>
  );
}
