import { computed, effect, Injectable, signal } from '@angular/core';

import { Product } from '../core/models';

export interface CartLine {
  productId: string;
  sku: string;
  name: string;
  imageUrl: string | null;
  unitPrice: number;
  currency: string;
  quantity: number;
}

const STORAGE_KEY = 'shop.cart';
/** The orders service accepts 1–999 per line. */
export const MAX_QUANTITY = 999;

/** The shopping cart, kept in the browser (localStorage) until the order is placed. */
@Injectable({ providedIn: 'root' })
export class CartStore {
  private readonly state = signal<CartLine[]>(restore());

  readonly lines = this.state.asReadonly();
  readonly count = computed(() => this.state().reduce((sum, line) => sum + line.quantity, 0));
  readonly total = computed(() =>
    this.state().reduce((sum, line) => sum + line.unitPrice * line.quantity, 0),
  );
  readonly currency = computed(() => this.state()[0]?.currency ?? 'EUR');
  /** Orders are priced in one currency. */
  readonly mixedCurrencies = computed(
    () => new Set(this.state().map((line) => line.currency)).size > 1,
  );

  constructor() {
    effect(() => localStorage.setItem(STORAGE_KEY, JSON.stringify(this.state())));
  }

  add(product: Product, quantity = 1): void {
    this.state.update((lines) => {
      const existing = lines.find((line) => line.productId === product.id);
      if (existing) {
        return lines.map((line) =>
          line === existing ? { ...line, quantity: clamp(line.quantity + quantity) } : line,
        );
      }
      return [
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
      ];
    });
  }

  setQuantity(productId: string, quantity: number): void {
    if (quantity < 1) {
      this.remove(productId);
      return;
    }
    this.state.update((lines) =>
      lines.map((line) =>
        line.productId === productId ? { ...line, quantity: clamp(quantity) } : line,
      ),
    );
  }

  remove(productId: string): void {
    this.state.update((lines) => lines.filter((line) => line.productId !== productId));
  }

  clear(): void {
    this.state.set([]);
  }
}

function clamp(quantity: number): number {
  return Math.max(1, Math.min(MAX_QUANTITY, Math.floor(quantity)));
}

function restore(): CartLine[] {
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]');
    return Array.isArray(saved) ? (saved as CartLine[]) : [];
  } catch {
    return [];
  }
}
