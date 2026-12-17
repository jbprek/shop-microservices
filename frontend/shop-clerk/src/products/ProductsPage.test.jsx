import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { categories, mouse, page } from '../test/fixtures';
import { fakeHttp, renderAt } from '../test/render';
import { ProductsPage } from './ProductsPage';

describe('ProductsPage', () => {
  it('registers a product in a leaf category', async () => {
    const register = vi.fn(() => ({ ...mouse, id: 'p9', name: 'Mug' }));
    const http = fakeHttp({
      '/api/categories': categories,
      '/api/products': (options) => (options?.method === 'POST' ? register() : page([mouse])),
    });
    renderAt(<ProductsPage />, { http });

    expect(await screen.findByText('Optical mouse')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Register product' }));
    const dialog = screen.getByRole('dialog');

    await userEvent.click(within(dialog).getByRole('button', { name: 'Register' }));
    expect(within(dialog).getAllByText('Required').length).toBeGreaterThan(0);
    expect(register).not.toHaveBeenCalled();

    await userEvent.type(within(dialog).getByLabelText(/SKU/), 'mug-001');
    await userEvent.type(within(dialog).getByLabelText(/Name/), 'Mug');
    await userEvent.type(within(dialog).getByLabelText(/Price/), '4.5');
    await userEvent.click(within(dialog).getByRole('combobox', { name: /Category/ }));
    await userEvent.click(screen.getByRole('option', { name: 'Hardware > Mouse' }));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Register' }));

    await waitFor(() => expect(register).toHaveBeenCalled());
    expect(http).toHaveBeenCalledWith('/api/products', {
      method: 'POST',
      body: expect.objectContaining({
        sku: 'MUG-001',
        name: 'Mug',
        price: 4.5,
        currency: 'EUR',
        categoryId: 'mouse',
      }),
    });
    expect(await screen.findByText('Mug registered')).toBeInTheDocument();
  });

  it('discontinues a product after asking', async () => {
    const http = fakeHttp({
      '/api/categories': categories,
      '/api/products': page([mouse]),
      '/api/products/p1/discontinue': { ...mouse, status: 'DISCONTINUED' },
    });
    renderAt(<ProductsPage />, { http });

    await userEvent.click(await screen.findByRole('button', { name: 'Actions for Optical mouse' }));
    await userEvent.click(screen.getByRole('menuitem', { name: 'Discontinue' }));
    await userEvent.click(
      within(screen.getByRole('dialog')).getByRole('button', { name: 'Discontinue' }),
    );

    expect(http).toHaveBeenCalledWith('/api/products/p1/discontinue', { method: 'POST' });
    expect(await screen.findByText('Optical mouse discontinued')).toBeInTheDocument();
  });

  it('filters by the category in the URL', async () => {
    const http = fakeHttp({ '/api/categories': categories, '/api/products': page([]) });
    renderAt(<ProductsPage />, { url: '/?category=hw&size=50', http });

    expect(await screen.findByText('No products in this category.')).toBeInTheDocument();
    expect(http).toHaveBeenCalledWith('/api/products', {
      query: { page: 0, size: 50, categoryId: 'hw' },
    });
  });
});
