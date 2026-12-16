import { TextField, Typography } from '@mui/material';
import { useState } from 'react';

import { useCreateCategory } from '../core/api';
import { FormDialog } from '../shell/FormDialog';

/**
 * Adds a category at the top (parent null) or below `parent`.
 *
 * @param {object} props
 * @param {import('../core/models').Category | null} props.parent
 * @param {() => void} props.onClose
 * @param {(category: import('../core/models').Category) => void} props.onCreated
 */
export function CategoryDialog({ parent, onClose, onCreated }) {
  const create = useCreateCategory();
  const [name, setName] = useState('');
  const [submitted, setSubmitted] = useState(false);
  const error = submitted && !name.trim() ? 'Required' : undefined;

  const save = () => {
    setSubmitted(true);
    if (name.trim()) {
      create.mutate({ name: name.trim(), parentId: parent?.id ?? null }, { onSuccess: onCreated });
    }
  };

  return (
    <FormDialog
      open
      title={parent ? 'New subcategory' : 'New top-level category'}
      submit="Add"
      busy={create.isPending}
      onSubmit={save}
      onClose={onClose}
    >
      {parent && <Typography color="text.secondary">Below {parent.pathName}</Typography>}
      <TextField
        label="Name"
        autoFocus
        value={name}
        onChange={(event) => setName(event.target.value)}
        error={Boolean(error)}
        helperText={error ?? 'Must be unique among its siblings'}
        slotProps={{ htmlInput: { maxLength: 100 } }}
      />
    </FormDialog>
  );
}
