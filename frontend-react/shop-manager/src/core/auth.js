import { UserManager, WebStorageStateStore } from 'oidc-client-ts';

import { rolesOf } from './roles';

/**
 * Where to go after the login page; travels through Keycloak in the OIDC `state`.
 *
 * @typedef {object} SigninState
 * @property {string} [returnUrl]
 */

/**
 * Authorization code flow with PKCE against the configured issuer. Tokens live in session storage and are renewed
 * with the refresh token before they expire.
 *
 * @param {import('./config').AppConfig} config
 * @param {string} [origin] where Keycloak sends the user back
 */
export function createUserManager(config, origin = window.location.origin) {
  return new UserManager({
    authority: config.issuer,
    client_id: config.clientId,
    redirect_uri: `${origin}/`,
    post_logout_redirect_uri: `${origin}/`,
    response_type: 'code',
    scope: 'openid profile email',
    automaticSilentRenew: true,
    revokeTokensOnSignout: true,
    userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  });
}

/**
 * The claims of a JWT, or null if it is not one. Tokens are decoded, not verified: the API verifies them.
 *
 * @param {string | undefined} token
 * @returns {Record<string, unknown> | null}
 */
export function decode(token) {
  const body = token?.split('.')[1];
  if (!body) {
    return null;
  }
  try {
    const base64 = body.replace(/-/g, '+').replace(/_/g, '/');
    const bytes = Uint8Array.from(atob(base64), (char) => char.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes));
  } catch {
    return null;
  }
}

/**
 * The roles in the user's access token (not the ID token: that is what the API checks).
 *
 * @param {import('oidc-client-ts').User | null | undefined} user
 */
export function rolesOfUser(user) {
  return rolesOf(decode(user?.access_token));
}
