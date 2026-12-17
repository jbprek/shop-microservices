import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { cartStore } from '../cart/cart';
import { mug } from '../cart/cart.test';
import { renderRoutes } from '../test/render';
import { fakeSession } from '../test/session';
import { Shell } from './Shell';

let session;
vi.mock('../core/session', () => ({ useSession: () => session }));

const routes = [
  { path: '/', element: <Shell />, children: [{ index: true, element: <p>Home</p> }] },
];

describe('Shell', () => {
  it('offers sign in and sign up to visitors, and counts the cart', async () => {
    session = fakeSession();
    cartStore.clear();
    cartStore.add(mug, 3);
    renderRoutes(routes);

    expect(screen.getByRole('link', { name: 'Cart, 3 items' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Sign up' }));
    expect(session.signUp).toHaveBeenCalled();
  });

  it('shows the signed-in customer with their account menu', async () => {
    session = fakeSession({ roles: ['user'] });
    renderRoutes(routes);

    await userEvent.click(screen.getByRole('button', { name: 'alice' }));
    await userEvent.click(screen.getByRole('menuitem', { name: 'Sign out' }));

    expect(session.logout).toHaveBeenCalled();
    expect(screen.queryByRole('button', { name: 'Sign up' })).not.toBeInTheDocument();
  });
});
