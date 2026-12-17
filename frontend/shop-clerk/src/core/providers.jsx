import { CssBaseline, ThemeProvider } from '@mui/material';
import { MutationCache, QueryCache, QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { createContext, useContext, useState } from 'react';
import { AuthProvider } from 'react-oidc-context';

import { ApiError, messageOf } from './errors';
import { createHttp } from './http';
import { NotificationProvider, useNotify } from './notifications';
import { theme } from './theme';

/** @type {import('react').Context<import('./config').AppConfig | null>} */
export const ConfigContext = createContext(null);
/** @type {import('react').Context<import('./http').Http | null>} */
export const HttpContext = createContext(null);

/** @returns {import('./config').AppConfig} */
export function useConfig() {
  const config = useContext(ConfigContext);
  if (!config) {
    throw new Error('useConfig outside AppProviders');
  }
  return config;
}

/** @returns {import('./http').Http} */
export function useHttp() {
  const http = useContext(HttpContext);
  if (!http) {
    throw new Error('useHttp outside AppProviders');
  }
  return http;
}

/** Retry only what may go away by itself: no answer, or a server error. Never 4xx. */
export function shouldRetry(failures, error) {
  return error instanceof ApiError && (error.status === 0 || error.status >= 500) && failures < 2;
}

/**
 * The query client. Failed queries and mutations are shown in a snackbar, unless they set `meta: { quiet: true }`
 * because the component shows the error itself.
 */
function QueryLayer({ children }) {
  const notify = useNotify();
  const [client] = useState(
    () =>
      new QueryClient({
        queryCache: new QueryCache({
          onError: (error, query) => {
            if (!query.meta?.quiet) {
              notify({ message: messageOf(error), severity: 'error' });
            }
          },
        }),
        mutationCache: new MutationCache({
          onError: (error, _variables, _context, mutation) => {
            if (!mutation.meta?.quiet) {
              notify({ message: messageOf(error), severity: 'error' });
            }
          },
        }),
        defaultOptions: { queries: { retry: shouldRetry, staleTime: 10_000 } },
      }),
  );
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

/**
 * Theme, messages, sign-in, settings and the API client for the whole app.
 *
 * @param {object} props
 * @param {import('./config').AppConfig} props.config
 * @param {import('oidc-client-ts').UserManager} props.userManager
 * @param {(returnUrl: string) => void} props.onSignedIn after Keycloak sent the user back: go where they were going
 * @param {import('react').ReactNode} props.children
 */
export function AppProviders({ config, userManager, onSignedIn, children }) {
  const [http] = useState(() =>
    createHttp(config.apiUrl, async () => (await userManager.getUser())?.access_token),
  );
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <NotificationProvider>
        <AuthProvider
          userManager={userManager}
          onSigninCallback={(user) => onSignedIn(user?.state?.returnUrl ?? '/')}
        >
          <ConfigContext.Provider value={config}>
            <HttpContext.Provider value={http}>
              <QueryLayer>{children}</QueryLayer>
            </HttpContext.Provider>
          </ConfigContext.Provider>
        </AuthProvider>
      </NotificationProvider>
    </ThemeProvider>
  );
}
