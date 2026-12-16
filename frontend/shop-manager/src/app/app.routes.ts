import { Routes } from '@angular/router';

import { requireRole } from './core/guards';

export const routes: Routes = [
  {
    path: '',
    canActivate: [requireRole('manager')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'overview' },
      {
        path: 'overview',
        loadComponent: () => import('./overview/overview-page').then((m) => m.OverviewPage),
        title: 'Overview · Shop manager',
      },
      {
        path: 'orders',
        loadComponent: () => import('./orders/orders-page').then((m) => m.OrdersPage),
        title: 'Orders · Shop manager',
      },
      {
        path: 'products',
        loadComponent: () => import('./products/products-page').then((m) => m.ProductsPage),
        title: 'Products · Shop manager',
      },
      {
        path: 'categories',
        loadComponent: () => import('./categories/categories-page').then((m) => m.CategoriesPage),
        title: 'Categories · Shop manager',
      },
      {
        path: 'stock',
        loadComponent: () => import('./stock/stock-page').then((m) => m.StockPage),
        title: 'Stock · Shop manager',
      },
    ],
  },
  {
    path: 'no-access',
    loadComponent: () => import('./shell/no-access-page').then((m) => m.NoAccessPage),
    title: 'No access · Shop manager',
  },
  { path: '**', redirectTo: '' },
];
