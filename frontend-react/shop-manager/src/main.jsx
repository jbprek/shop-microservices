import '@fontsource/roboto/400.css';
import '@fontsource/roboto/500.css';
import '@fontsource/roboto/700.css';

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { RouterProvider } from 'react-router';

import { createUserManager } from './core/auth';
import { loadConfig } from './core/config';
import { AppProviders } from './core/providers';
import { createRouter } from './router';

const root = createRoot(document.getElementById('root'));

loadConfig()
  .then((config) => {
    const router = createRouter();
    root.render(
      <StrictMode>
        <AppProviders
          config={config}
          userManager={createUserManager(config)}
          onSignedIn={(returnUrl) => void router.navigate(returnUrl, { replace: true })}
        >
          <RouterProvider router={router} />
        </AppProviders>
      </StrictMode>,
    );
  })
  .catch((error) => {
    console.error(error);
    document.getElementById('root').innerHTML =
      '<p style="font-family: sans-serif; padding: 2rem">The shop could not start. Please try again later.</p>';
  });
