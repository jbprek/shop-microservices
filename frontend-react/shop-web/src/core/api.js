import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { useHttp } from './providers';

/**
 * @typedef {import('./models').Category} Category
 * @typedef {import('./models').Product} Product
 * @typedef {import('./models').Order} Order
 *
 * @typedef {object} ProductQuery
 * @property {string | null} [categoryId] also finds products in the categories below it
 * @property {number} [page] zero-based
 * @property {number} [size]
 *
 * @typedef {object} OrderItem
 * @property {string} productId
 * @property {number} quantity 1–999
 */

export const PRODUCT_PAGE_SIZES = [12, 24, 48];

/** Orders are polled at most this often while their stock is being reserved. */
export const ORDER_POLL_MS = 1500;
const ORDER_POLL_MAX = 40;

// ---- Catalog (public)

/** All categories (data: Category[]). */
export function useCategories() {
  const http = useHttp();
  return useQuery({
    queryKey: ['categories'],
    queryFn: () => http('/api/categories'),
    staleTime: 60_000,
  });
}

/**
 * One page of products by name (data: Page<Product>); the previous page stays shown while the next one loads.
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
 * One product (data: Product). Quiet: the page says "does not exist" itself.
 *
 * @param {string} id
 */
export function useProduct(id) {
  const http = useHttp();
  return useQuery({
    queryKey: ['product', id],
    queryFn: () => http(`/api/products/${encodeURIComponent(id)}`),
    meta: { quiet: true },
  });
}

// ---- Orders (the signed-in customer's own)

/** The signed-in customer's orders (data: Order[]). */
export function useMyOrders() {
  const http = useHttp();
  return useQuery({ queryKey: ['orders', 'mine'], queryFn: () => http('/api/orders') });
}

/**
 * One order (data: Order); asked again every 1.5 s while it is PLACED, i.e. until inventory has answered.
 *
 * @param {string} id
 */
export function useOrder(id) {
  const http = useHttp();
  return useQuery({
    queryKey: ['order', id],
    queryFn: () => http(`/api/orders/${encodeURIComponent(id)}`),
    meta: { quiet: true },
    refetchInterval: (query) =>
      query.state.data?.status === 'PLACED' && query.state.dataUpdateCount < ORDER_POLL_MAX
        ? ORDER_POLL_MS
        : false,
  });
}

/**
 * Places an order: `mutate(items: OrderItem[])`, resolving to the Order. The customer is the signed-in user (the
 * token's subject), so only the items are sent.
 */
export function usePlaceOrder() {
  const http = useHttp();
  const client = useQueryClient();
  return useMutation({
    mutationFn: (items) => http('/api/orders', { method: 'POST', body: { items } }),
    onSuccess: (order) => {
      client.setQueryData(['order', order.id], order);
      void client.invalidateQueries({ queryKey: ['orders'] });
    },
  });
}

/** Cancels an order: `mutate({ id, reason })`, reason may be null; resolves to the Order. */
export function useCancelOrder() {
  const http = useHttp();
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ id, reason }) =>
      http(`/api/orders/${encodeURIComponent(id)}/cancel`, {
        method: 'POST',
        body: { reason },
      }),
    onSuccess: (order) => {
      client.setQueryData(['order', order.id], order);
      void client.invalidateQueries({ queryKey: ['orders'] });
    },
  });
}
