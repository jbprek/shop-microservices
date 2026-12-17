import { lazy } from 'react';
import { createBrowserRouter, Navigate, Outlet } from 'react-router';

import { RequireRole } from './core/RequireRole';
import { Shell } from './shell/Shell';

/** Everyone in this app needs this role (or one above it). */
export const APP_ROLE = 'manager';

const OverviewPage = lazy(() =>
  import('./overview/OverviewPage').then((m) => ({ default: m.OverviewPage })),
);
const OrdersPage = lazy(() =>
  import('./orders/OrdersPage').then((m) => ({ default: m.OrdersPage })),
);
const ProductsPage = lazy(() =>
  import('./products/ProductsPage').then((m) => ({ default: m.ProductsPage })),
);
const CategoriesPage = lazy(() =>
  import('./categories/CategoriesPage').then((m) => ({ default: m.CategoriesPage })),
);
const StockPage = lazy(() => import('./stock/StockPage').then((m) => ({ default: m.StockPage })));
const NoAccessPage = lazy(() =>
  import('./shell/NoAccessPage').then((m) => ({ default: m.NoAccessPage })),
);

export function createRouter() {
  return createBrowserRouter([
    {
      element: <Shell role={APP_ROLE} />,
      children: [
        {
          element: (
            <RequireRole role={APP_ROLE}>
              <Outlet />
            </RequireRole>
          ),
          children: [
            { index: true, element: <Navigate to="/overview" replace /> },
            { path: 'overview', element: <OverviewPage /> },
            { path: 'orders', element: <OrdersPage /> },
            { path: 'products', element: <ProductsPage /> },
            { path: 'categories', element: <CategoriesPage /> },
            { path: 'stock', element: <StockPage /> },
          ],
        },
        { path: 'no-access', element: <NoAccessPage /> },
        { path: '*', element: <Navigate to="/" replace /> },
      ],
    },
  ]);
}
