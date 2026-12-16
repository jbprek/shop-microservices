import { useMemo, useSyncExternalStore } from 'react';

/**
 * @typedef {object} CartLine
 * @property {string} productId
 * @property {string} sku
 * @property {string} name
 * @property {string | null} imageUrl
 * @property {number} unitPrice the price when it was added; the order captures the current price
 * @property {string} currency
 * @property {number} quantity 1–999
 *
 * @typedef {object} CartStore
 * @property {(listener: () => void) => () => void} subscribe returns the unsubscribe function
 * @property {() => CartLine[]} lines the current lines (a new array after every change)
 * @property {(product: import('../core/models').Product, quantity?: number) => void} add
 * @property {(productId: string, quantity: number) => void} setQuantity below 1 removes the line
 * @property {(productId: string) => void} remove
 * @property {() => void} clear
 */

export const STORAGE_KEY = 'shop.cart';
/** The orders service accepts 1–999 per line. */
export const MAX_QUANTITY = 999;

/**
 * The shopping cart, kept in the browser (localStorage) until the order is placed; shared by all tabs.
 *
 * @param {Storage} [storage]
 * @returns {CartStore}
 */
export function createCartStore(storage = window.localStorage) {
  let lines = restore(storage);
  const listeners = new Set();

  const set = (next) => {
    lines = next;
    storage.setItem(STORAGE_KEY, JSON.stringify(next));
    listeners.forEach((listener) => listener());
  };

  // Another tab changed the cart
  window.addEventListener('storage', (event) => {
    if (event.key === STORAGE_KEY) {
      lines = restore(storage);
      listeners.forEach((listener) => listener());
    }
  });

  return {
    subscribe: (listener) => {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    lines: () => lines,
    add: (product, quantity = 1) => {
      const existing = lines.find((line) => line.productId === product.id);
      set(
        existing
          ? lines.map((line) =>
              line === existing ? { ...line, quantity: clamp(line.quantity + quantity) } : line,
            )
          : [
              ...lines,
              {
                productId: product.id,
                sku: product.sku,
                name: product.name,
                imageUrl: product.imageUrl,
                unitPrice: product.price,
                currency: product.currency,
                quantity: clamp(quantity),
              },
            ],
      );
    },
    setQuantity: (productId, quantity) =>
      set(
        quantity < 1
          ? lines.filter((line) => line.productId !== productId)
          : lines.map((line) =>
              line.productId === productId ? { ...line, quantity: clamp(quantity) } : line,
            ),
      ),
    remove: (productId) => set(lines.filter((line) => line.productId !== productId)),
    clear: () => set([]),
  };
}

export const cartStore = createCartStore();

/**
 * The cart with its totals (`lines`, `count`, `total`, `currency`, `mixedCurrencies`) and the store's changes.
 * Orders are priced in one currency, so mixed currencies cannot be ordered.
 *
 * @param {CartStore} [store]
 */
export function useCart(store = cartStore) {
  const lines = useSyncExternalStore(store.subscribe, store.lines);
  return useMemo(
    () => ({
      lines,
      count: lines.reduce((sum, line) => sum + line.quantity, 0),
      total: lines.reduce((sum, line) => sum + line.unitPrice * line.quantity, 0),
      currency: lines[0]?.currency ?? 'EUR',
      mixedCurrencies: new Set(lines.map((line) => line.currency)).size > 1,
      add: store.add,
      setQuantity: store.setQuantity,
      remove: store.remove,
      clear: store.clear,
    }),
    [lines, store],
  );
}

function clamp(quantity) {
  return Math.max(1, Math.min(MAX_QUANTITY, Math.floor(quantity)));
}

function restore(storage) {
  try {
    const saved = JSON.parse(storage.getItem(STORAGE_KEY) ?? '[]');
    return Array.isArray(saved) ? saved : [];
  } catch {
    return [];
  }
}
