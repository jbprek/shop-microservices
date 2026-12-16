import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { order, page } from '../test/fixtures';
import { fakeHttp, renderAt } from '../test/render';
import { OrdersPage } from './OrdersPage';

describe('OrdersPage', () => {
  it('searches by status and customer name, keeping the filters in the URL', async () => {
    const http = fakeHttp({ '/api/orders/search': page([order]) });
    const { router } = renderAt(<OrdersPage />, { url: '/?status=CONFIRMED', http });

    expect(await screen.findByText('alice')).toBeInTheDocument();
    expect(http).toHaveBeenCalledWith('/api/orders/search', {
      query: { page: 0, size: 20, status: 'CONFIRMED', customer: undefined },
    });

    await userEvent.type(screen.getByLabelText('Customer'), 'ALI');
    await waitFor(() =>
      expect(router.state.location.search).toBe('?status=CONFIRMED&customer=ALI'),
    );
    await waitFor(() =>
      expect(http).toHaveBeenCalledWith('/api/orders/search', {
        query: { page: 0, size: 20, status: 'CONFIRMED', customer: 'ALI' },
      }),
    );
  });

  it('opens an order in the side panel and completes it', async () => {
    const completed = { ...order, status: 'COMPLETED', closedAt: '2026-12-02T10:00:00Z' };
    const http = fakeHttp({
      '/api/orders/search': page([order]),
      '/api/orders/o1234567890': order,
      '/api/orders/o1234567890/complete': completed,
    });
    renderAt(<OrdersPage />, { http });

    await userEvent.click(await screen.findByText('o1234567'));
    const panel = await screen.findByRole('presentation');
    expect(within(panel).getByText('u-alice')).toBeInTheDocument();

    await userEvent.click(within(panel).getByRole('button', { name: 'Mark as completed' }));
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Complete order?' })).getByRole('button', {
        name: 'Complete',
      }),
    );

    expect(http).toHaveBeenCalledWith('/api/orders/o1234567890/complete', { method: 'POST' });
    expect(await screen.findByText('Order o1234567 completed')).toBeInTheDocument();
  });

  it('cancels with a reason, which is required', async () => {
    const http = fakeHttp({
      '/api/orders/search': page([order]),
      '/api/orders/o1234567890': order,
      '/api/orders/o1234567890/cancel': {
        ...order,
        status: 'CANCELLED',
        closingReason: 'Out of stock',
      },
    });
    renderAt(<OrdersPage />, { url: '/?selected=o1234567890', http });

    const panel = await screen.findByRole('presentation');
    await userEvent.click(within(panel).getByRole('button', { name: 'Cancel order' }));
    const confirm = within(panel).getByRole('button', { name: 'Cancel order' });
    expect(confirm).toBeDisabled();

    await userEvent.type(within(panel).getByLabelText('Reason for the customer'), 'Out of stock');
    await userEvent.click(confirm);

    expect(http).toHaveBeenCalledWith('/api/orders/o1234567890/cancel', {
      method: 'POST',
      body: { reason: 'Out of stock' },
    });
    expect(await screen.findByText('Order o1234567 cancelled')).toBeInTheDocument();
  });
});
