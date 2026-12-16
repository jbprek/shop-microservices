import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';

import { Role } from './roles';
import { Session } from './session';

/**
 * Lets a route through when the user is signed in with the role (or one above it). Not signed in: off to the login
 * page, then back. Signed in without the role: the "no access" page.
 */
export function requireRole(role: Role): CanActivateFn {
  return (_route, state) => {
    const session = inject(Session);
    const router = inject(Router);
    return session.check().pipe(
      map(({ isAuthenticated }) => {
        if (!isAuthenticated) {
          session.login(state.url);
          return false;
        }
        return session.hasRole(role) ? true : router.parseUrl('/no-access');
      }),
    );
  };
}
