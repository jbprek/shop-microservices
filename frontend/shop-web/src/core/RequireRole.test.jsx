import { screen } from '@testing-library/react';

import { fakeSession } from '../test/session';
import { renderRoutes } from '../test/render';
import { RequireRole } from './RequireRole';

let session;
vi.mock('./session', () => ({ useSession: () => session }));

const routes = [
  {
    path: '/orders',
    element: (
      <RequireRole role="user">
        <p>Secret orders</p>
      </RequireRole>
    ),
  },
  { path: '/no-access', element: <p>No access page</p> },
];

describe('RequireRole', () => {
  it('sends visitors to the login page, to come back to the same URL', () => {
    session = fakeSession();
    renderRoutes(routes, '/orders?x=1');

    expect(screen.queryByText('Secret orders')).not.toBeInTheDocument();
    expect(session.login).toHaveBeenCalledWith('/orders?x=1');
  });

  it('waits while the login is being restored', () => {
    session = fakeSession({ loading: true });
    renderRoutes(routes, '/orders');

    expect(screen.getByRole('progressbar')).toBeInTheDocument();
    expect(session.login).not.toHaveBeenCalled();
  });

  it('lets a user with the role through', () => {
    session = fakeSession({ roles: ['user'] });
    renderRoutes(routes, '/orders');

    expect(screen.getByText('Secret orders')).toBeInTheDocument();
  });

  it('shows "no access" to a user without the role', async () => {
    session = fakeSession({ roles: ['clerk'] });
    renderRoutes(routes, '/orders');

    expect(await screen.findByText('No access page')).toBeInTheDocument();
  });
});
