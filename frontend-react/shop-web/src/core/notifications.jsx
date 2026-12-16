import { Alert, Button, Snackbar } from '@mui/material';
import { createContext, useCallback, useContext, useState } from 'react';

/**
 * @typedef {object} Notification
 * @property {string} message
 * @property {'success' | 'info' | 'error'} [severity] default info
 * @property {{ label: string, run: () => void }} [action] a button in the message
 *
 * @typedef {(notification: Notification) => void} Notify
 */

/** @type {import('react').Context<Notify>} */
const NotifyContext = createContext(() => undefined);

/** Shows one message at a time at the bottom of the screen. */
export function NotificationProvider({ children }) {
  const [current, setCurrent] = useState(null);
  const notify = useCallback(
    (notification) => setCurrent({ ...notification, key: Date.now() }),
    [],
  );
  const close = () => setCurrent(null);

  return (
    <NotifyContext.Provider value={notify}>
      {children}
      <Snackbar
        key={current?.key}
        open={current !== null}
        autoHideDuration={current?.severity === 'error' ? 6000 : 3000}
        onClose={(_, reason) => reason !== 'clickaway' && close()}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        <Alert
          severity={current?.severity ?? 'info'}
          variant="filled"
          onClose={close}
          action={
            current?.action && (
              <Button
                color="inherit"
                size="small"
                onClick={() => {
                  current.action?.run();
                  close();
                }}
              >
                {current.action.label}
              </Button>
            )
          }
        >
          {current?.message}
        </Alert>
      </Snackbar>
    </NotifyContext.Provider>
  );
}

/** @returns {Notify} */
export function useNotify() {
  return useContext(NotifyContext);
}
