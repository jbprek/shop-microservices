import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { CatalogApi, InventoryApi } from './api';
import { APP_CONFIG } from './app-config';

describe('clerk API', () => {
  let http: HttpTestingController;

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
  });

  afterEach(() => http.verify());

  it('reads every product page by page', () => {
    let names: string[] = [];
    TestBed.inject(CatalogApi)
      .allProducts()
      .subscribe((products) => (names = products.map((p) => p.name)));

    http
      .expectOne('http://api/api/products?page=0&size=100')
      .flush({ content: [{ name: 'A' }], page: 0, hasNext: true });
    http
      .expectOne('http://api/api/products?page=1&size=100')
      .flush({ content: [{ name: 'B' }], page: 1, hasNext: false });

    expect(names).toEqual(['A', 'B']);
  });

  it('changes a price and discontinues', () => {
    const api = TestBed.inject(CatalogApi);

    api.changePrice('p1', 5.2, 'EUR').subscribe();
    const price = http.expectOne('http://api/api/products/p1/price');
    expect(price.request.method).toBe('PUT');
    expect(price.request.body).toEqual({ price: 5.2, currency: 'EUR' });
    price.flush({});

    api.discontinue('p1').subscribe();
    expect(http.expectOne('http://api/api/products/p1/discontinue').request.method).toBe('POST');
  });

  it('creates categories and books goods receipts', () => {
    TestBed.inject(CatalogApi).createCategory('Mugs', 'c1').subscribe();
    expect(http.expectOne('http://api/api/categories').request.body).toEqual({
      name: 'Mugs',
      parentId: 'c1',
    });

    TestBed.inject(InventoryApi).receive('p1', 10).subscribe();
    expect(http.expectOne('http://api/api/inventory/p1/receipts').request.body).toEqual({
      quantity: 10,
    });
  });
});
