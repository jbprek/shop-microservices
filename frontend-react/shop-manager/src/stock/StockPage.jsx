import LocalShippingIcon from '@mui/icons-material/LocalShipping';
import RefreshIcon from '@mui/icons-material/Refresh';
import SearchIcon from '@mui/icons-material/Search';
import {
  Button,
  Chip,
  FormControlLabel,
  InputAdornment,
  LinearProgress,
  Paper,
  Stack,
  Switch,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import { useMemo, useState } from 'react';

import { useStock } from '../core/api';
import { useNotify } from '../core/notifications';
import { PageHeader } from '../shell/PageHeader';
import { level, LOW_STOCK } from './level';
import { ReceiveDialog } from './ReceiveDialog';

const LEVEL_COLOR = { out: 'error', low: 'warning', ok: 'default' };

/** Stock per product, from inventory, named from the catalog. */
export function StockPage() {
  const stock = useStock();
  const notify = useNotify();
  const [search, setSearch] = useState('');
  const [lowOnly, setLowOnly] = useState(false);
  const [receiving, setReceiving] = useState(null);

  const visible = useMemo(() => {
    const term = search.trim().toLowerCase();
    return (stock.data ?? []).filter(
      (row) =>
        (!term || row.name.toLowerCase().includes(term) || row.sku.toLowerCase().includes(term)) &&
        (!lowOnly || row.available <= LOW_STOCK),
    );
  }, [stock.data, search, lowOnly]);

  return (
    <>
      <PageHeader title="Stock">
        <Button variant="outlined" startIcon={<RefreshIcon />} onClick={() => void stock.refetch()}>
          Refresh
        </Button>
      </PageHeader>
      <Stack direction="row" spacing={3} sx={{ mb: 2, alignItems: 'center', flexWrap: 'wrap' }}>
        <TextField
          label="Search"
          placeholder="Name or SKU"
          value={search}
          onChange={(event) => setSearch(event.target.value)}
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
        <FormControlLabel
          control={
            <Switch checked={lowOnly} onChange={(event) => setLowOnly(event.target.checked)} />
          }
          label={`Only ${LOW_STOCK} or fewer available`}
        />
      </Stack>
      <TableContainer component={Paper} variant="outlined">
        {stock.isFetching && <LinearProgress />}
        <Table>
          <TableHead>
            <TableRow>
              <TableCell>Product</TableCell>
              <TableCell align="right">On hand</TableCell>
              <TableCell align="right">Reserved</TableCell>
              <TableCell align="right">Available</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {visible.map((row) => (
              <TableRow key={row.productId} hover>
                <TableCell>
                  {row.name}
                  <Typography variant="body2" color="text.secondary">
                    {row.sku}
                  </Typography>
                </TableCell>
                <TableCell align="right">{row.onHand}</TableCell>
                <TableCell align="right">{row.reserved}</TableCell>
                <TableCell align="right">
                  <Chip
                    size="small"
                    label={row.available}
                    color={LEVEL_COLOR[level(row.available)]}
                  />
                </TableCell>
                <TableCell align="right">
                  <Button
                    variant="outlined"
                    startIcon={<LocalShippingIcon />}
                    onClick={() => setReceiving(row)}
                  >
                    Receive
                  </Button>
                </TableCell>
              </TableRow>
            ))}
            {!stock.isPending && visible.length === 0 && (
              <TableRow>
                <TableCell colSpan={5} sx={{ color: 'text.secondary' }}>
                  No stock matches.
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
      </TableContainer>
      {receiving && (
        <ReceiveDialog
          row={receiving}
          onClose={() => setReceiving(null)}
          onReceived={(received) => {
            notify({
              message: `${receiving.name}: ${received.onHand} on hand`,
              severity: 'success',
            });
            setReceiving(null);
          }}
        />
      )}
    </>
  );
}
