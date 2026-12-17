import { createCartStore, MAX_QUANTITY, STORAGE_KEY } from './cart';

export const mug = {
  id: 'p1',
  sku: 'MUG-1',
  name: 'Mug',
  price: 4.5,
  currency: 'EUR',
  status: 'ACTIVE',
  categoryId: 'c1',
  categoryPath: [{ id: 'c1', name: 'Home' }],
  categoryPathName: 'Home',
  imageUrl: null,
  description: null,
};
export const tea = { ...mug, id: 'p2', sku: 'TEA-1', name: 'Tea', price: 7 };

describe('cart store', () => {
  it('adds products, merging the same product into one line', () => {
    const cart = createCartStore(localStorage);
    cart.add(mug);
    cart.add(mug, 2);
    cart.add(tea);

    expect(cart.lines().map((line) => [line.sku, line.quantity])).toEqual([
      ['MUG-1', 3],
      ['TEA-1', 1],
    ]);
  });

  it('keeps quantities between 1 and the maximum; 0 removes the line', () => {
    const cart = createCartStore(localStorage);
    cart.add(mug);
    cart.setQuantity('p1', 5000);
    expect(cart.lines()[0].quantity).toBe(MAX_QUANTITY);

    cart.setQuantity('p1', 0);
    expect(cart.lines()).toEqual([]);
  });

  it('survives a reload through localStorage and tells its listeners', () => {
    const cart = createCartStore(localStorage);
    const listener = vi.fn();
    cart.subscribe(listener);
    cart.add(tea, 2);

    expect(listener).toHaveBeenCalled();
    expect(createCartStore(localStorage).lines()).toEqual([
      expect.objectContaining({ productId: 'p2', quantity: 2 }),
    ]);

    cart.clear();
    expect(JSON.parse(localStorage.getItem(STORAGE_KEY))).toEqual([]);
  });

  it('ignores a damaged saved cart', () => {
    localStorage.setItem(STORAGE_KEY, '{not json');
    expect(createCartStore(localStorage).lines()).toEqual([]);
  });
});
