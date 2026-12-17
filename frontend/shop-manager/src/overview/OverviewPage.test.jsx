import { screen, waitFor } from '@testing-library/react';

import { order, page } from '../test/fixtures';
import { fakeHttp, renderAt } from '../test/render';
import { OverviewPage } from './OverviewPage';

describe('OverviewPage', () => {
  it('counts orders per status from the search totals, and lists the latest', async () => {
    const http = fakeHttp({
      '/api/orders/search': (options) => {
        const { status } = options.query;
        return status
          ? page([], { totalElements: status === 'CONFIRMED' ? 42 : 0 })
          : page([order]);
      },
    });
    renderAt(<OverviewPage />, { http });

    await waitFor(() => expect(screen.getByLabelText('Confirmed orders')).toHaveTextContent('42'));
    expect(screen.getByLabelText('Rejected orders')).toHaveTextContent('0');
    expect(http).toHaveBeenCalledWith('/api/orders/search', {
      query: { page: 0, size: 1, status: 'CONFIRMED', customer: undefined },
    });
    expect(screen.getByRole('link', { name: /alice/ })).toHaveAttribute(
      'href',
      '/orders?selected=o1234567890',
    );
  });
});
