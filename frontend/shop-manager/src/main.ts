import { bootstrapApplication } from '@angular/platform-browser';

import { App } from './app/app';
import { appConfig } from './app/app.config';
import { loadConfig } from './app/core/app-config';

loadConfig()
  .then((config) => bootstrapApplication(App, appConfig(config)))
  .catch((err) => {
    console.error(err);
    document.body.innerHTML =
      '<p style="font: 16px sans-serif; padding: 2rem">The shop could not start. Please try again later.</p>';
  });
