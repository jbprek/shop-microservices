import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { OrderApi } from './api';
import { APP_CONFIG } from './app-config';

describe('OrderApi', () => {
  let http: HttpTestingController;
  let api: OrderApi;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: APP_CONFIG,
          useValue: { apiUrl: 'http://api', issuer: 'http://idp', clientId: 'shop-manager' },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    api = TestBed.inject(OrderApi);
  });

  afterEach(() => http.verify());

  it('searches with only the filters that are set', () => {
    api.search({ status: 'PLACED', customer: '  ali ', page: 1 }).subscribe();
    http
      .expectOne('http://api/api/orders/search?page=1&size=20&status=PLACED&customer=ali')
      .flush({});

    api.search({ customer: '   ' }).subscribe();
    http.expectOne('http://api/api/orders/search?page=0&size=20').flush({});
  });

  it('counts orders by status from the page total', () => {
    let count = -1;
    api.count('CONFIRMED').subscribe((n) => (count = n));

    http
      .expectOne('http://api/api/orders/search?page=0&size=1&status=CONFIRMED')
      .flush({ totalElements: 42 });

    expect(count).toBe(42);
  });

  it('completes and cancels orders', () => {
    api.complete('o1').subscribe();
    expect(http.expectOne('http://api/api/orders/o1/complete').request.method).toBe('POST');

    api.cancel('o1', 'Out of stock').subscribe();
    expect(http.expectOne('http://api/api/orders/o1/cancel').request.body).toEqual({
      reason: 'Out of stock',
    });
  });
});
