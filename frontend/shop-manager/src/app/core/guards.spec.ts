import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { firstValueFrom, Observable, of } from 'rxjs';

import { requireRole } from './guards';
import { Role } from './roles';
import { Session } from './session';

describe('requireRole', () => {
  const session = { check: vi.fn(), hasRole: vi.fn(), login: vi.fn() };

  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: Session, useValue: session }],
    });
  });

  function run(role: Role): Promise<boolean | UrlTree> {
    const result = TestBed.runInInjectionContext(() =>
      requireRole(role)({} as ActivatedRouteSnapshot, { url: '/products' } as RouterStateSnapshot),
    );
    return firstValueFrom(result as Observable<boolean | UrlTree>);
  }

  it('sends visitors to the login page and back', async () => {
    session.check.mockReturnValue(of({ isAuthenticated: false }));

    expect(await run('manager')).toBe(false);
    expect(session.login).toHaveBeenCalledWith('/products');
  });

  it('lets a user with the role through', async () => {
    session.check.mockReturnValue(of({ isAuthenticated: true }));
    session.hasRole.mockReturnValue(true);

    expect(await run('manager')).toBe(true);
  });

  it('shows "no access" to a user without the role', async () => {
    session.check.mockReturnValue(of({ isAuthenticated: true }));
    session.hasRole.mockReturnValue(false);

    expect(String(await run('manager'))).toBe('/no-access');
  });
});
