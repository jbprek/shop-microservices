import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { EMPTY, expand, map, Observable, reduce } from 'rxjs';

import { APP_CONFIG } from './app-config';
import { Category, Page, Product, Stock } from './models';

export interface NewProduct {
  sku: string;
  name: string;
  price: number;
  currency: string;
  categoryId: string;
  imageUrl: string | null;
  description: string | null;
}

/** The catalog: reads are public, changes need the clerk role. */
@Injectable({ providedIn: 'root' })
export class CatalogApi {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  categories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${this.api}/api/categories`);
  }

  createCategory(name: string, parentId: string | null): Observable<Category> {
    return this.http.post<Category>(`${this.api}/api/categories`, { name, parentId });
  }

  products(query: {
    categoryId?: string | null;
    page?: number;
    size?: number;
  }): Observable<Page<Product>> {
    let params = new HttpParams().set('page', query.page ?? 0).set('size', query.size ?? 20);
    if (query.categoryId) {
      params = params.set('categoryId', query.categoryId);
    }
    return this.http.get<Page<Product>>(`${this.api}/api/products`, { params });
  }

  /** Every product, read page by page (100 per page, the API's maximum). */
  allProducts(): Observable<Product[]> {
    return this.products({ page: 0, size: 100 }).pipe(
      expand((page) => (page.hasNext ? this.products({ page: page.page + 1, size: 100 }) : EMPTY)),
      map((page) => page.content),
      reduce((all, content) => all.concat(content), [] as Product[]),
    );
  }

  register(product: NewProduct): Observable<Product> {
    return this.http.post<Product>(`${this.api}/api/products`, product);
  }

  changePrice(id: string, price: number, currency: string): Observable<Product> {
    return this.http.put<Product>(`${this.api}/api/products/${encodeURIComponent(id)}/price`, {
      price,
      currency,
    });
  }

  discontinue(id: string): Observable<Product> {
    return this.http.post<Product>(
      `${this.api}/api/products/${encodeURIComponent(id)}/discontinue`,
      null,
    );
  }
}

/** Stock levels and goods receipts (clerk role). */
@Injectable({ providedIn: 'root' })
export class InventoryApi {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  all(): Observable<Stock[]> {
    return this.http.get<Stock[]>(`${this.api}/api/inventory`);
  }

  receive(productId: string, quantity: number): Observable<Stock> {
    return this.http.post<Stock>(
      `${this.api}/api/inventory/${encodeURIComponent(productId)}/receipts`,
      { quantity },
    );
  }
}
