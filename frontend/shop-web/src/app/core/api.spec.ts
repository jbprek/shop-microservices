import { HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';

import { CatalogApi, OrderApi } from './api';
import { APP_CONFIG } from './app-config';
import { errorInterceptor, messageOf } from './errors';

describe('API services', () => {
  let http: HttpTestingController;
  const snackBar = { open: vi.fn() };

  beforeEach(() => {
    snackBar.open.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        {
          provide: APP_CONFIG,
          useValue: { apiUrl: 'http://api', issuer: 'http://idp', clientId: 'shop-web' },
        },
        { provide: MatSnackBar, useValue: snackBar },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pages products, filtered by category when one is chosen', () => {
    const api = TestBed.inject(CatalogApi);

    api.products({ page: 2, size: 24 }).subscribe();
    http.expectOne('http://api/api/products?page=2&size=24').flush({ content: [] });

    api.products({ categoryId: 'c1' }).subscribe();
    http.expectOne('http://api/api/products?page=0&size=12&categoryId=c1').flush({ content: [] });
  });

  it('places an order with the items only: the customer comes from the token', () => {
    TestBed.inject(OrderApi)
      .place([{ productId: 'p1', quantity: 2 }])
      .subscribe();

    const request = http.expectOne('http://api/api/orders');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ items: [{ productId: 'p1', quantity: 2 }] });
    request.flush({});
  });

  it('shows the problem detail of a failed call', () => {
    TestBed.inject(OrderApi)
      .cancel('o1', null)
      .subscribe({ error: () => undefined });

    http
      .expectOne('http://api/api/orders/o1/cancel')
      .flush(
        { title: 'Business rule violated', detail: 'Order cannot be cancelled' },
        { status: 422, statusText: '' },
      );

    expect(snackBar.open).toHaveBeenCalledWith(
      'Order cannot be cancelled',
      'Close',
      expect.anything(),
    );
  });

  it('leaves errors of quiet requests to the caller', () => {
    TestBed.inject(OrderApi)
      .get('o1', true)
      .subscribe({ error: () => undefined });

    http.expectOne('http://api/api/orders/o1').flush(null, { status: 404, statusText: '' });

    expect(snackBar.open).not.toHaveBeenCalled();
  });

  it('explains common failures', () => {
    expect(messageOf(new HttpErrorResponse({ status: 0 }))).toContain('not reachable');
    expect(messageOf(new HttpErrorResponse({ status: 403 }))).toContain('not allowed');
    expect(messageOf(new HttpErrorResponse({ status: 500, error: { title: 'Boom' } }))).toBe(
      'Boom',
    );
    expect(messageOf(new Error('x'))).toBe('Something went wrong');
  });
});
