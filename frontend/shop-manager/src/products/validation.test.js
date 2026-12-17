import { categories } from '../test/fixtures';
import { leafCategories, toNewProduct, validateProduct } from './validation';

const form = {
  sku: 'mug-001',
  name: ' Mug ',
  price: '4.5',
  currency: 'eur',
  categoryId: 'mouse',
  imageUrl: '',
  description: '  ',
};

describe('product validation', () => {
  it('accepts a valid form and normalises it for the API', () => {
    expect(validateProduct(form)).toEqual({});
    expect(toNewProduct(form)).toEqual({
      sku: 'MUG-001',
      name: 'Mug',
      price: 4.5,
      currency: 'EUR',
      categoryId: 'mouse',
      imageUrl: null,
      description: null,
    });
  });

  it('checks fields like the catalog does', () => {
    expect(
      validateProduct({
        ...form,
        sku: 'MU',
        name: ' ',
        price: '0',
        currency: 'EURO',
        categoryId: '',
        imageUrl: 'ftp://x',
      }),
    ).toEqual({
      sku: expect.any(String),
      name: 'Required',
      price: 'Must be more than 0',
      currency: expect.any(String),
      categoryId: 'Required',
      imageUrl: 'An http(s) URL',
    });
  });

  it('offers only leaf categories', () => {
    expect(leafCategories(categories).map((category) => category.id)).toEqual(['mouse']);
  });
});
