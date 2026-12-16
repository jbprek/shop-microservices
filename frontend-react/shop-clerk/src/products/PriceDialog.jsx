import { Stack, TextField, Typography } from '@mui/material';
import { useState } from 'react';

import { useChangePrice } from '../core/api';
import { FormDialog } from '../shell/FormDialog';
import { currencyError, priceError } from './validation';

/**
 * Changes a product's list price. Orders already placed keep the price they captured.
 *
 * @param {object} props
 * @param {import('../core/models').Product} props.product
 * @param {() => void} props.onClose
 * @param {(product: import('../core/models').Product) => void} props.onChanged
 */
export function PriceDialog({ product, onClose, onChanged }) {
  const changePrice = useChangePrice();
  const [price, setPrice] = useState(String(product.price));
  const [currency, setCurrency] = useState(product.currency);
  const errors = { price: priceError(price), currency: currencyError(currency) };

  const save = () => {
    if (!errors.price && !errors.currency) {
      changePrice.mutate(
        { id: product.id, price: Number(price), currency: currency.trim().toUpperCase() },
        { onSuccess: onChanged },
      );
    }
  };

  return (
    <FormDialog
      open
      title="Change price"
      submit="Save"
      busy={changePrice.isPending}
      onSubmit={save}
      onClose={onClose}
    >
      <Typography color="text.secondary">
        {product.name} ({product.sku})
      </Typography>
      <Stack direction="row" spacing={2}>
        <TextField
          label="New price"
          type="number"
          autoFocus
          fullWidth
          value={price}
          onChange={(event) => setPrice(event.target.value)}
          error={Boolean(errors.price)}
          helperText={errors.price}
          slotProps={{ htmlInput: { min: 0.01, step: 0.01 } }}
        />
        <TextField
          label="Currency"
          fullWidth
          value={currency}
          onChange={(event) => setCurrency(event.target.value)}
          error={Boolean(errors.currency)}
          helperText={errors.currency}
          slotProps={{ htmlInput: { maxLength: 3 } }}
        />
      </Stack>
    </FormDialog>
  );
}
