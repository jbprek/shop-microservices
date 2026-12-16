import { Routes } from '@angular/router';

import { requireRole } from './core/guards';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./catalog/catalog-page').then((m) => m.CatalogPage),
    title: 'Shop',
  },
  {
    path: 'products/:id',
    loadComponent: () => import('./catalog/product-page').then((m) => m.ProductPage),
    title: 'Product · Shop',
  },
  {
    path: 'cart',
    loadComponent: () => import('./cart/cart-page').then((m) => m.CartPage),
    title: 'Cart · Shop',
  },
  {
    path: 'orders',
    canActivate: [requireRole('user')],
    loadComponent: () => import('./orders/my-orders-page').then((m) => m.MyOrdersPage),
    title: 'My orders · Shop',
  },
  {
    path: 'orders/:id',
    canActivate: [requireRole('user')],
    loadComponent: () => import('./orders/order-page').then((m) => m.OrderPage),
    title: 'Order · Shop',
  },
  {
    path: 'no-access',
    loadComponent: () => import('./shell/no-access-page').then((m) => m.NoAccessPage),
    title: 'No access · Shop',
  },
  { path: '**', redirectTo: '' },
];
