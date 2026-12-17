import { TextField, Typography } from '@mui/material';
import { useState } from 'react';

import { useReceive } from '../core/api';
import { FormDialog } from '../shell/FormDialog';

export const MAX_RECEIPT = 100_000;

/**
 * Books a goods receipt: the delivered quantity is added to the stock on hand.
 *
 * @param {object} props
 * @param {import('../core/api').StockRow} props.row
 * @param {() => void} props.onClose
 * @param {(stock: import('../core/models').Stock) => void} props.onReceived
 */
export function ReceiveDialog({ row, onClose, onReceived }) {
  const receive = useReceive();
  const [quantity, setQuantity] = useState('1');
  const amount = Number(quantity);
  const error =
    Number.isInteger(amount) && amount >= 1 && amount <= MAX_RECEIPT
      ? undefined
      : 'Between 1 and 100,000';

  return (
    <FormDialog
      open
      title="Receive goods"
      submit="Book receipt"
      busy={receive.isPending}
      onSubmit={() =>
        !error &&
        receive.mutate({ productId: row.productId, quantity: amount }, { onSuccess: onReceived })
      }
      onClose={onClose}
    >
      <Typography color="text.secondary">
        {row.name} ({row.sku}) · {row.onHand} on hand
      </Typography>
      <TextField
        label="Quantity received"
        type="number"
        autoFocus
        value={quantity}
        onChange={(event) => setQuantity(event.target.value)}
        error={Boolean(error)}
        helperText={error}
        slotProps={{ htmlInput: { min: 1, max: MAX_RECEIPT } }}
      />
    </FormDialog>
  );
}
