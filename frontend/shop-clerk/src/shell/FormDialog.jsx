import { Button, Dialog, DialogActions, DialogContent, DialogTitle, Stack } from '@mui/material';

/**
 * A dialog around a form: Enter submits, Cancel closes. Validation messages come from the fields, not the browser.
 *
 * @param {object} props
 * @param {boolean} props.open
 * @param {string} props.title
 * @param {string} props.submit the label of the submit button
 * @param {boolean} [props.busy] disables it
 * @param {() => void} props.onSubmit
 * @param {() => void} props.onClose
 * @param {import('react').ReactNode} props.children the fields
 */
export function FormDialog({ open, title, submit, busy, onSubmit, onClose, children }) {
  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <form
        noValidate
        onSubmit={(event) => {
          event.preventDefault();
          onSubmit();
        }}
      >
        <DialogTitle>{title}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {children}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={busy}>
            {submit}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
