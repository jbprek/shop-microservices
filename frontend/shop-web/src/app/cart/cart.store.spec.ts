import { TestBed } from '@angular/core/testing';

import { Product } from '../core/models';
import { CartStore, MAX_QUANTITY } from './cart.store';

const mug: Product = {
  id: 'p1',
  sku: 'MUG-1',
  name: 'Mug',
  price: 4.5,
  currency: 'EUR',
  status: 'ACTIVE',
  categoryId: 'c1',
  categoryPath: [],
  categoryPathName: 'Home',
  imageUrl: null,
  description: null,
};
const tea: Product = { ...mug, id: 'p2', sku: 'TEA-1', name: 'Tea', price: 7 };

describe('CartStore', () => {
  let cart: CartStore;

  beforeEach(() => {
    localStorage.clear();
    cart = TestBed.inject(CartStore);
  });

  it('adds products, merging the same product into one line', () => {
    cart.add(mug);
    cart.add(mug, 2);
    cart.add(tea);

    expect(cart.lines().map((line) => [line.sku, line.quantity])).toEqual([
      ['MUG-1', 3],
      ['TEA-1', 1],
    ]);
    expect(cart.count()).toBe(4);
    expect(cart.total()).toBe(3 * 4.5 + 7);
  });

  it('keeps quantities between 1 and the maximum; 0 removes the line', () => {
    cart.add(mug);
    cart.setQuantity('p1', 5000);
    expect(cart.lines()[0].quantity).toBe(MAX_QUANTITY);

    cart.setQuantity('p1', 0);
    expect(cart.lines()).toEqual([]);
  });

  it('notices products priced in different currencies', () => {
    cart.add(mug);
    cart.add({ ...tea, currency: 'USD' });
    expect(cart.mixedCurrencies()).toBe(true);
  });

  it('survives a reload through localStorage', () => {
    cart.add(tea, 2);
    TestBed.tick();

    TestBed.resetTestingModule();
    const restored = TestBed.inject(CartStore);

    expect(restored.lines()).toEqual([expect.objectContaining({ productId: 'p2', quantity: 2 })]);
    restored.clear();
    TestBed.tick();
    expect(JSON.parse(localStorage.getItem('shop.cart')!)).toEqual([]);
  });
});
