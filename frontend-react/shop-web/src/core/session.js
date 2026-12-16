import { useMemo } from 'react';
import { useAuth } from 'react-oidc-context';

import { rolesOfUser } from './auth';
import { useConfig } from './providers';

const here = () => window.location.pathname + window.location.search;

/**
 * @typedef {object} Session
 * @property {boolean} loading true until the stored login has been read, and while Keycloak's answer is processed
 * @property {boolean} authenticated
 * @property {string} username
 * @property {(role: import('./roles').Role) => boolean} hasRole
 * @property {(returnUrl?: string) => void} login
 * @property {(returnUrl?: string) => void} [signUp] Keycloak's registration page (`prompt=create`); customers only
 * @property {() => void} logout
 * @property {string} accountUrl Keycloak's account console: profile and password
 */

/**
 * Who is signed in, with which roles; and signing in, up and out.
 *
 * @returns {Session}
 */
export function useSession() {
  const auth = useAuth();
  const { issuer } = useConfig();
  const roles = useMemo(() => rolesOfUser(auth.user), [auth.user]);

  return {
    loading: auth.isLoading,
    authenticated: auth.isAuthenticated,
    username: auth.user?.profile.preferred_username ?? '',
    hasRole: (role) => roles.has(role),
    login: (returnUrl = here()) => void auth.signinRedirect({ state: { returnUrl } }),
    signUp: (returnUrl = here()) =>
      void auth.signinRedirect({ state: { returnUrl }, prompt: 'create' }),
    logout: () => void auth.signoutRedirect(),
    accountUrl: `${issuer}/account`,
  };
}
