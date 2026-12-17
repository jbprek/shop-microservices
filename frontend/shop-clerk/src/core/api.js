import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { useHttp } from './providers';

/**
 * @typedef {import('./http').Http} Http
 * @typedef {import('./models').Product} Product
 * @typedef {import('./models').Stock} Stock
 *
 * @typedef {object} ProductQuery
 * @property {string | null} [categoryId] also finds products in the categories below it
 * @property {number} [page] zero-based
 * @property {number} [size]
 *
 * @typedef {object} NewProduct what the catalog needs to register a product
 * @property {string} sku 3–32 of A-Z, 0-9 and '-'
 * @property {string} name
 * @property {number} price more than 0
 * @property {string} currency ISO 4217
 * @property {string} categoryId a category without subcategories
 * @property {string | null} imageUrl
 * @property {string | null} description
 *
 * @typedef {Stock & { name: string }} StockRow stock named from the catalog
 */

export const PRODUCT_PAGE_SIZES = [20, 50, 100];
/** The catalog's maximum page size. */
const MAX_PAGE_SIZE = 100;

const productPath = (id) => `/api/products/${encodeURIComponent(id)}`;

// ---- Categories

/**
 * All categories (data: Category[]).
 */
export function useCategories() {
  const http = useHttp();
  return useQuery({ queryKey: ['categories'], queryFn: () => http('/api/categories') });
}

/**
 * Adds a category: `mutate({ name, parentId })`, parentId null for a top-level one.
 */
export function useCreateCategory() {
  const http = useHttp();
  const client = useQueryClient();
  return useMutation({
    mutationFn: (category) => http('/api/categories', { method: 'POST', body: category }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['categories'] }),
  });
}

// ---- Products

/**
 * One page of products by name (data: Page<Product>).
 *
 * @param {ProductQuery} query
 */
export function useProducts({ categoryId, page = 0, size = PRODUCT_PAGE_SIZES[0] }) {
  const http = useHttp();
  return useQuery({
    queryKey: ['products', { categoryId, page, size }],
    queryFn: () => http('/api/products', { query: { page, size, categoryId } }),
    placeholderData: keepPreviousData,
  });
}

/**
 * Every product, read page by page (stock names its products from these).
 *
 * @param {Http} http
 * @returns {Promise<Product[]>}
 */
export async function allProducts(http) {
  const products = [];
  for (let page = 0; ; page++) {
    const result = await http('/api/products', {
      query: { page, size: MAX_PAGE_SIZE },
    });
    products.push(...result.content);
    if (!result.hasNext) {
      return products;
    }
  }
}

function useProductChange(change) {
  const http = useHttp();
  const client = useQueryClient();
  return useMutation({
    mutationFn: (input) => change(http, input),
    onSuccess: () => client.invalidateQueries({ queryKey: ['products'] }),
  });
}

/**
 * Registers a product: `mutate(newProduct: NewProduct)`; resolves to the Product.
 */
export const useRegisterProduct = () =>
  useProductChange((http, product) => http('/api/products', { method: 'POST', body: product }));

/**
 * Changes the list price: `mutate({ id, price, currency })`; resolves to the Product.
 */
export const useChangePrice = () =>
  useProductChange((http, { id, price, currency }) =>
    http(`${productPath(id)}/price`, { method: 'PUT', body: { price, currency } }),
  );

/**
 * Discontinues a product: `mutate(id)`; resolves to the Product.
 */
export const useDiscontinue = () =>
  useProductChange((http, id) => http(`${productPath(id)}/discontinue`, { method: 'POST' }));

// ---- Stock

/**
 * Stock per product from inventory, named from the catalog, by name.
 *
 * (data: StockRow[])
 */
export function useStock() {
  const http = useHttp();
  return useQuery({
    queryKey: ['stock'],
    queryFn: async () => {
      const [stock, products] = await Promise.all([http('/api/inventory'), allProducts(http)]);
      const names = new Map(products.map((product) => [product.id, product.name]));
      return stock
        .map((item) => ({ ...item, name: names.get(item.productId) ?? '(unknown product)' }))
        .sort((a, b) => a.name.localeCompare(b.name));
    },
  });
}

/**
 * Books a goods receipt: the delivered quantity is added to the stock on hand.
 *
 * `mutate({ productId, quantity })`; resolves to the Stock.
 */
export function useReceive() {
  const http = useHttp();
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ productId, quantity }) =>
      http(`/api/inventory/${encodeURIComponent(productId)}/receipts`, {
        method: 'POST',
        body: { quantity },
      }),
    onSuccess: (stock) =>
      client.setQueryData(['stock'], (rows) =>
        rows?.map((row) => (row.productId === stock.productId ? { ...row, ...stock } : row)),
      ),
  });
}
