import { MenuItem, Stack, TextField } from '@mui/material';
import { useState } from 'react';

import { useRegisterProduct } from '../core/api';
import { FormDialog } from '../shell/FormDialog';
import { leafCategories, toNewProduct, validateProduct } from './validation';

const EMPTY = {
  sku: '',
  name: '',
  price: '',
  currency: 'EUR',
  categoryId: '',
  imageUrl: '',
  description: '',
};

/**
 * Registers a product. Errors appear once the form has been submitted.
 *
 * @param {object} props
 * @param {import('../core/models').Category[]} props.categories
 * @param {() => void} props.onClose
 * @param {(product: import('../core/models').Product) => void} props.onRegistered
 */
export function ProductDialog({ categories, onClose, onRegistered }) {
  const register = useRegisterProduct();
  const [form, setForm] = useState(EMPTY);
  const [submitted, setSubmitted] = useState(false);
  const errors = submitted ? validateProduct(form) : {};
  const leaves = leafCategories(categories);

  const field = (name) => ({
    value: form[name],
    onChange: (event) => setForm({ ...form, [name]: event.target.value }),
    error: Boolean(errors[name]),
    helperText: errors[name],
  });

  const save = () => {
    setSubmitted(true);
    if (Object.keys(validateProduct(form)).length === 0) {
      register.mutate(toNewProduct(form), { onSuccess: onRegistered });
    }
  };

  return (
    <FormDialog
      open
      title="Register product"
      submit="Register"
      busy={register.isPending}
      onSubmit={save}
      onClose={onClose}
    >
      <Stack direction="row" spacing={2}>
        <TextField
          label="SKU"
          placeholder="MUG-001"
          required
          fullWidth
          autoFocus
          {...field('sku')}
          helperText={errors.sku ?? "3–32 letters, digits or '-'"}
        />
        <TextField
          label="Name"
          required
          fullWidth
          {...field('name')}
          slotProps={{ htmlInput: { maxLength: 200 } }}
        />
      </Stack>
      <Stack direction="row" spacing={2}>
        <TextField
          label="Price"
          type="number"
          required
          fullWidth
          {...field('price')}
          slotProps={{ htmlInput: { min: 0.01, step: 0.01 } }}
        />
        <TextField
          label="Currency"
          required
          fullWidth
          {...field('currency')}
          slotProps={{ htmlInput: { maxLength: 3 } }}
        />
      </Stack>
      <TextField
        select
        label="Category"
        required
        {...field('categoryId')}
        helperText={errors.categoryId ?? 'Only categories without subcategories hold products'}
      >
        {leaves.map((category) => (
          <MenuItem key={category.id} value={category.id}>
            {category.pathName}
          </MenuItem>
        ))}
      </TextField>
      <TextField label="Image URL" type="url" placeholder="https://…" {...field('imageUrl')} />
      <TextField
        label="Description"
        multiline
        minRows={3}
        {...field('description')}
        slotProps={{ htmlInput: { maxLength: 4000 } }}
      />
    </FormDialog>
  );
}
