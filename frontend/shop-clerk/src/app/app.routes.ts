import { Routes } from '@angular/router';

import { requireRole } from './core/guards';

export const routes: Routes = [
  {
    path: '',
    canActivate: [requireRole('clerk')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'products' },
      {
        path: 'products',
        loadComponent: () => import('./products/products-page').then((m) => m.ProductsPage),
        title: 'Products · Shop clerk',
      },
      {
        path: 'categories',
        loadComponent: () => import('./categories/categories-page').then((m) => m.CategoriesPage),
        title: 'Categories · Shop clerk',
      },
      {
        path: 'stock',
        loadComponent: () => import('./stock/stock-page').then((m) => m.StockPage),
        title: 'Stock · Shop clerk',
      },
    ],
  },
  {
    path: 'no-access',
    loadComponent: () => import('./shell/no-access-page').then((m) => m.NoAccessPage),
    title: 'No access · Shop clerk',
  },
  { path: '**', redirectTo: '' },
];
