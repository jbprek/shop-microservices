import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { APP_CONFIG } from './app-config';
import { QUIET } from './errors';
import { Category, Order, Page, Product } from './models';

/** The catalog: public reads. */
@Injectable({ providedIn: 'root' })
export class CatalogApi {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  categories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${this.api}/api/categories`);
  }

  products(query: {
    categoryId?: string | null;
    page?: number;
    size?: number;
  }): Observable<Page<Product>> {
    let params = new HttpParams().set('page', query.page ?? 0).set('size', query.size ?? 12);
    if (query.categoryId) {
      params = params.set('categoryId', query.categoryId);
    }
    return this.http.get<Page<Product>>(`${this.api}/api/products`, { params });
  }

  product(id: string): Observable<Product> {
    return this.http.get<Product>(`${this.api}/api/products/${encodeURIComponent(id)}`);
  }
}

/** The signed-in customer's orders. The customer is taken from the token, never sent. */
@Injectable({ providedIn: 'root' })
export class OrderApi {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  place(items: { productId: string; quantity: number }[]): Observable<Order> {
    return this.http.post<Order>(`${this.api}/api/orders`, { items });
  }

  mine(): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.api}/api/orders`);
  }

  /** `quiet`: errors are left to the caller, e.g. while polling. */
  get(id: string, quiet = false): Observable<Order> {
    return this.http.get<Order>(`${this.api}/api/orders/${encodeURIComponent(id)}`, {
      context: new HttpContext().set(QUIET, quiet),
    });
  }

  cancel(id: string, reason: string | null): Observable<Order> {
    return this.http.post<Order>(`${this.api}/api/orders/${encodeURIComponent(id)}/cancel`, {
      reason,
    });
  }
}
