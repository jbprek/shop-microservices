import { CssBaseline, ThemeProvider } from '@mui/material';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';

import { NotificationProvider } from '../core/notifications';
import { ConfigContext, HttpContext } from '../core/providers';
import { theme } from '../core/theme';

export const testConfig = {
  apiUrl: 'http://api',
  issuer: 'http://idp/realms/shop',
  clientId: 'shop-manager-react',
};

/**
 * A vi.fn() standing in for the API: answers by path (exact, or with a query string); an answer can be a function
 * of the request options. An unknown path fails like a 404.
 *
 * @param {Record<string, unknown>} answers
 */
export function fakeHttp(answers) {
  return vi.fn(async (path, options) => {
    const key = Object.keys(answers).find(
      (candidate) => candidate === path || path.startsWith(candidate + '?'),
    );
    if (key === undefined) {
      const { ApiError } = await import('../core/errors');
      throw new ApiError(404, { detail: `No fake for ${path}` });
    }
    const answer = answers[key];
    return typeof answer === 'function' ? answer(options) : answer;
  });
}

/** Renders routes at a URL, with a fresh query client that does not retry. */
export function renderRoutes(routes, url = '/', http = fakeHttp({})) {
  const router = createMemoryRouter(routes, { initialEntries: [url] });
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  const result = render(
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <NotificationProvider>
        <ConfigContext.Provider value={testConfig}>
          <HttpContext.Provider value={http}>
            <QueryClientProvider client={client}>
              <RouterProvider router={router} />
            </QueryClientProvider>
          </HttpContext.Provider>
        </ConfigContext.Provider>
      </NotificationProvider>
    </ThemeProvider>,
  );
  return { ...result, router };
}

export function renderAt(element, { path = '/', url = path, http } = {}) {
  return renderRoutes(
    [
      { path, element },
      { path: '*', element: <p>Elsewhere</p> },
    ],
    url,
    http,
  );
}
