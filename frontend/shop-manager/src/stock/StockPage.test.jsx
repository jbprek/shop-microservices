import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { mouse, page } from '../test/fixtures';
import { fakeHttp, renderAt } from '../test/render';
import { level } from './level';
import { StockPage } from './StockPage';

const stock = [
  { productId: 'p1', sku: 'MOUSE-1', onHand: 3, reserved: 1, available: 2 },
  { productId: 'p2', sku: 'KEY-1', onHand: 50, reserved: 0, available: 50 },
];

describe('StockPage', () => {
  it('flags products that are out of stock or running low', () => {
    expect([level(0), level(-1), level(5), level(6)]).toEqual(['out', 'out', 'low', 'ok']);
  });

  it('names the stock from the catalog, filters it, and books a receipt', async () => {
    const http = fakeHttp({
      '/api/inventory': stock,
      '/api/products': page([mouse, { ...mouse, id: 'p2', name: 'Keyboard' }]),
      '/api/inventory/p1/receipts': { ...stock[0], onHand: 13, available: 12 },
    });
    renderAt(<StockPage />, { http });

    expect(await screen.findByText('Keyboard')).toBeInTheDocument();
    await userEvent.click(screen.getByLabelText('Only 5 or fewer available'));
    expect(screen.queryByText('Keyboard')).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Receive' }));
    const dialog = screen.getByRole('dialog');
    await userEvent.clear(within(dialog).getByLabelText('Quantity received'));
    await userEvent.type(within(dialog).getByLabelText('Quantity received'), '10');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Book receipt' }));

    expect(http).toHaveBeenCalledWith('/api/inventory/p1/receipts', {
      method: 'POST',
      body: { quantity: 10 },
    });
    expect(await screen.findByText('Optical mouse: 13 on hand')).toBeInTheDocument();
    // 12 available now: no longer low, so the filter hides it
    expect(screen.queryByText('Optical mouse')).not.toBeInTheDocument();
    await userEvent.click(screen.getByLabelText('Only 5 or fewer available'));
    expect(screen.getByText('13')).toBeInTheDocument();
  });
});
