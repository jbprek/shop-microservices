import { screen } from '@testing-library/react';

import { fakeSession } from '../test/session';
import { renderRoutes } from '../test/render';
import { RequireRole } from './RequireRole';

let session;
vi.mock('./session', () => ({ useSession: () => session }));

const routes = [
  {
    path: '/products',
    element: (
      <RequireRole role="manager">
        <p>Secret products</p>
      </RequireRole>
    ),
  },
  { path: '/no-access', element: <p>No access page</p> },
];

describe('RequireRole', () => {
  it('sends visitors to the login page, to come back to the same URL', () => {
    session = fakeSession();
    renderRoutes(routes, '/products?x=1');

    expect(screen.queryByText('Secret products')).not.toBeInTheDocument();
    expect(session.login).toHaveBeenCalledWith('/products?x=1');
  });

  it('waits while the login is being restored', () => {
    session = fakeSession({ loading: true });
    renderRoutes(routes, '/products');

    expect(screen.getByRole('progressbar')).toBeInTheDocument();
    expect(session.login).not.toHaveBeenCalled();
  });

  it('lets a user with the role through', () => {
    session = fakeSession({ roles: ['manager'] });
    renderRoutes(routes, '/products');

    expect(screen.getByText('Secret products')).toBeInTheDocument();
  });

  it('shows "no access" to a user without the role', async () => {
    session = fakeSession({ roles: ['clerk'] });
    renderRoutes(routes, '/products');

    expect(await screen.findByText('No access page')).toBeInTheDocument();
  });
});
