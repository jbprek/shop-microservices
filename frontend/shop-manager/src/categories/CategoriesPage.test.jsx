import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { categories } from '../test/fixtures';
import { fakeHttp, renderAt } from '../test/render';
import { CategoriesPage } from './CategoriesPage';

describe('CategoriesPage', () => {
  it('adds a subcategory below the chosen category', async () => {
    const http = fakeHttp({
      '/api/categories': (options) =>
        options?.method === 'POST'
          ? {
              id: 'kb',
              name: 'Keyboard',
              parentId: 'hw',
              path: [],
              pathName: 'Hardware > Keyboard',
            }
          : categories,
    });
    renderAt(<CategoriesPage />, { http });

    await userEvent.click(
      await screen.findByRole('button', { name: 'Add subcategory to Hardware' }),
    );
    const dialog = screen.getByRole('dialog');
    expect(within(dialog).getByText('Below Hardware')).toBeInTheDocument();
    await userEvent.type(within(dialog).getByLabelText('Name'), 'Keyboard');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Add' }));

    expect(http).toHaveBeenCalledWith('/api/categories', {
      method: 'POST',
      body: { name: 'Keyboard', parentId: 'hw' },
    });
    expect(await screen.findByText('Hardware > Keyboard added')).toBeInTheDocument();
  });
});
