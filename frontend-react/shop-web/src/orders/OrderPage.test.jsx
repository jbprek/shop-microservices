import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { fakeHttp, renderAt } from '../test/render';
import { OrderPage } from './OrderPage';

const order = {
  id: 'o1234567890',
  customerId: 'u1',
  customerName: 'alice',
  status: 'CONFIRMED',
  lines: [{ productId: 'p1', productName: 'Mug', quantity: 2, unitPrice: 4.5, lineTotal: 9 }],
  total: 9,
  currency: 'EUR',
  placedAt: '2026-12-01T10:00:00Z',
  closedAt: null,
  closingReason: null,
};

describe('OrderPage', () => {
  it('shows the order and cancels it with a reason', async () => {
    const http = fakeHttp({
      '/api/orders/o1234567890': order,
      '/api/orders/o1234567890/cancel': {
        ...order,
        status: 'CANCELLED',
        closingReason: 'Changed my mind',
      },
    });
    renderAt(<OrderPage />, { path: '/orders/:id', url: '/orders/o1234567890?placed=true', http });

    expect(await screen.findByRole('heading', { name: 'Order o1234567' })).toBeInTheDocument();
    expect(screen.getByText('Thank you! Your order has been placed.')).toBeInTheDocument();
    expect(screen.getByText('Confirmed')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Cancel order' }));
    await userEvent.type(
      screen.getByLabelText('Why are you cancelling? (optional)'),
      'Changed my mind',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Cancel order' }));

    expect(http).toHaveBeenCalledWith('/api/orders/o1234567890/cancel', {
      method: 'POST',
      body: { reason: 'Changed my mind' },
    });
    expect(await screen.findByText('Cancelled')).toBeInTheDocument();
    expect(screen.getByText('Changed my mind')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Cancel order' })).not.toBeInTheDocument();
  });

  it("says so for an order that does not exist (or is someone else's)", async () => {
    renderAt(<OrderPage />, { path: '/orders/:id', url: '/orders/nope', http: fakeHttp({}) });

    expect(await screen.findByText('This order does not exist.')).toBeInTheDocument();
  });
});
