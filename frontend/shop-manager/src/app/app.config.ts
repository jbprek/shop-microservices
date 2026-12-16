import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { MatIconRegistry } from '@angular/material/icon';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { authInterceptor, provideAuth } from 'angular-auth-oidc-client';

import { routes } from './app.routes';
import { APP_CONFIG, AppConfig } from './core/app-config';
import { authConfig } from './core/auth-config';
import { errorInterceptor } from './core/errors';
import { Session } from './core/session';

export function appConfig(config: AppConfig): ApplicationConfig {
  return {
    providers: [
      provideBrowserGlobalErrorListeners(),
      { provide: APP_CONFIG, useValue: config },
      provideRouter(routes, withComponentInputBinding()),
      provideHttpClient(withInterceptors([authInterceptor(), errorInterceptor])),
      provideAuth({ config: authConfig(config) }),
      provideAppInitializer(() => {
        // The icon font loaded in index.html
        inject(MatIconRegistry).setDefaultFontSetClass('material-symbols-outlined');
        inject(Session).start();
      }),
    ],
  };
}
