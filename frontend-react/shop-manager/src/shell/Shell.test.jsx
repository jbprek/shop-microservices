import { screen } from '@testing-library/react';

import { renderRoutes } from '../test/render';
import { fakeSession } from '../test/session';
import { Shell } from './Shell';

let session;
vi.mock('../core/session', () => ({ useSession: () => session }));

const routes = [
  {
    path: '/',
    element: <Shell role="manager" />,
    children: [{ index: true, element: <p>Home</p> }],
  },
];

describe('Shell', () => {
  it('shows the signed-in manager and the navigation', () => {
    session = fakeSession({ roles: ['manager'] });
    renderRoutes(routes);

    expect(screen.getByRole('button', { name: 'mike' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Stock' })).toHaveAttribute('href', '/stock');
  });

  it('hides the navigation from users without the role', () => {
    session = fakeSession({ roles: ['clerk'] });
    renderRoutes(routes);

    expect(screen.queryByRole('link', { name: 'Categories' })).not.toBeInTheDocument();
  });
});
