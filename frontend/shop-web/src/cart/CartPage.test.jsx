import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { fakeHttp, renderRoutes } from '../test/render';
import { fakeSession } from '../test/session';
import { cartStore } from './cart';
import { mug, tea } from './cart.test';
import { CartPage } from './CartPage';

let session;
vi.mock('../core/session', () => ({ useSession: () => session }));

const routes = [
  { path: '/cart', element: <CartPage /> },
  { path: '/orders/:id', element: <p>Order page</p> },
];

describe('CartPage', () => {
  beforeEach(() => {
    cartStore.clear();
    cartStore.add(mug, 2);
    cartStore.add(tea);
  });

  it('asks visitors to sign in or sign up, and brings them back to the cart', async () => {
    session = fakeSession();
    renderRoutes(routes, '/cart');

    await userEvent.click(screen.getByRole('button', { name: 'Sign in to order' }));
    expect(session.login).toHaveBeenCalledWith('/cart');
    await userEvent.click(screen.getByRole('button', { name: 'New here? Create an account' }));
    expect(session.signUp).toHaveBeenCalledWith('/cart');
  });

  it('places the order with the items only, empties the cart and shows the order', async () => {
    session = fakeSession({ roles: ['user'] });
    const http = fakeHttp({ '/api/orders': { id: 'o1', status: 'PLACED' } });
    const { router } = renderRoutes(routes, '/cart', http);

    await userEvent.click(screen.getByRole('button', { name: 'One more: Mug' }));
    await userEvent.click(screen.getByRole('button', { name: 'Place order' }));

    expect(http).toHaveBeenCalledWith('/api/orders', {
      method: 'POST',
      body: {
        items: [
          { productId: 'p1', quantity: 3 },
          { productId: 'p2', quantity: 1 },
        ],
      },
    });
    expect(await screen.findByText('Order page')).toBeInTheDocument();
    expect(router.state.location.search).toBe('?placed=true');
    expect(cartStore.lines()).toEqual([]);
  });

  it('refuses mixed currencies', () => {
    session = fakeSession({ roles: ['user'] });
    cartStore.add({ ...tea, id: 'p3', currency: 'USD' });
    renderRoutes(routes, '/cart');

    expect(
      screen.getByText('An order can only contain products priced in one currency.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Place order' })).toBeDisabled();
  });
});
