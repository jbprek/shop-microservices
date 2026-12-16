import { LogLevel, OpenIdConfiguration } from 'angular-auth-oidc-client';

import { AppConfig } from './app-config';

/**
 * Authorization code flow with PKCE against the identity provider (Keycloak in development, docs/adr/0023). The
 * access token is sent only to the API gateway (`secureRoutes`), never to other hosts.
 */
export function authConfig(
  config: AppConfig,
  origin = window.location.origin,
): OpenIdConfiguration {
  return {
    authority: config.issuer,
    clientId: config.clientId,
    redirectUrl: origin,
    postLogoutRedirectUri: origin,
    responseType: 'code',
    scope: 'openid profile email',
    useRefreshToken: true,
    silentRenew: true,
    renewTimeBeforeTokenExpiresInSeconds: 30,
    ignoreNonceAfterRefresh: true,
    triggerRefreshWhenIdTokenExpired: false,
    secureRoutes: [`${config.apiUrl}/`],
    logLevel: LogLevel.Warn,
  };
}
