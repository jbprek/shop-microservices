import { InjectionToken } from '@angular/core';

/**
 * Settings read at startup from `config.json`, so one build runs in every environment (docs/adr/0024). The container
 * writes the file from its environment variables; `public/config.json` holds the local development values.
 */
export interface AppConfig {
  /** Base URL of the API gateway, e.g. `http://localhost:9090`. */
  apiUrl: string;
  /** OpenID Connect issuer, e.g. `http://localhost:8180/realms/shop`. */
  issuer: string;
  /** This app's client in the identity provider. */
  clientId: string;
}

export const APP_CONFIG = new InjectionToken<AppConfig>('APP_CONFIG');

export async function loadConfig(url = 'config.json'): Promise<AppConfig> {
  const response = await fetch(url, { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`Cannot load ${url}: HTTP ${response.status}`);
  }
  const config = (await response.json()) as AppConfig;
  return { ...config, apiUrl: config.apiUrl.replace(/\/+$/, '') };
}
