import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { cartStore } from '../cart/cart';
import { mug, tea } from '../cart/cart.test';
import { fakeHttp, renderAt } from '../test/render';
import { CatalogPage } from './CatalogPage';

const categories = [
  { id: 'c1', name: 'Home', parentId: null, path: [], pathName: 'Home' },
  { id: 'c2', name: 'Kitchen', parentId: 'c1', path: [], pathName: 'Home > Kitchen' },
];
const page = (content) => ({
  content,
  page: 0,
  size: 12,
  totalElements: content.length,
  totalPages: 1,
  hasNext: false,
});

describe('CatalogPage', () => {
  beforeEach(() => cartStore.clear());

  it('lists the categories as a tree and the products of the chosen one', async () => {
    const http = fakeHttp({ '/api/categories': categories, '/api/products': page([mug]) });
    renderAt(<CatalogPage />, { url: '/?category=c2&page=1', http });

    expect(await screen.findByRole('heading', { name: 'Home > Kitchen' })).toBeInTheDocument();
    expect(screen.getByText('Mug')).toBeInTheDocument();
    expect(within(screen.getByRole('navigation')).getByText('Kitchen')).toBeInTheDocument();
    expect(http).toHaveBeenCalledWith('/api/products', {
      query: { page: 1, size: 12, categoryId: 'c2' },
    });
  });

  it('adds active products to the cart; discontinued ones cannot be ordered', async () => {
    const http = fakeHttp({
      '/api/categories': categories,
      '/api/products': page([mug, { ...tea, status: 'DISCONTINUED' }]),
    });
    renderAt(<CatalogPage />, { http });

    await userEvent.click(await screen.findByRole('button', { name: 'Add' }));

    expect(cartStore.lines()).toEqual([expect.objectContaining({ productId: 'p1', quantity: 1 })]);
    expect(screen.getByText('No longer available')).toBeInTheDocument();
    expect(await screen.findByText('Mug added to the cart')).toBeInTheDocument();
  });

  it('says so when there are no products', async () => {
    renderAt(<CatalogPage />, {
      http: fakeHttp({ '/api/categories': [], '/api/products': page([]) }),
    });

    expect(await screen.findByText('No products here yet.')).toBeInTheDocument();
  });
});
