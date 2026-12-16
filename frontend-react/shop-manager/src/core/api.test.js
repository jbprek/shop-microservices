import { fakeHttp } from '../test/render';
import { mouse, page } from '../test/fixtures';
import { allProducts } from './api';

describe('allProducts', () => {
  it('reads every page, 100 at a time', async () => {
    const http = fakeHttp({
      '/api/products': (options) => {
        const { page: number } = options.query;
        return number === 0
          ? page([mouse], { hasNext: true })
          : page([{ ...mouse, id: 'p2', name: 'Trackball' }], { page: 1, hasNext: false });
      },
    });

    expect((await allProducts(http)).map((product) => product.name)).toEqual([
      'Optical mouse',
      'Trackball',
    ]);
    expect(http).toHaveBeenNthCalledWith(1, '/api/products', { query: { page: 0, size: 100 } });
    expect(http).toHaveBeenNthCalledWith(2, '/api/products', { query: { page: 1, size: 100 } });
  });
});
