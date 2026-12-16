import { lazy } from 'react';
import { createBrowserRouter, Navigate } from 'react-router';

import { RequireRole } from './core/RequireRole';
import { Shell } from './shell/Shell';

const CatalogPage = lazy(() =>
  import('./catalog/CatalogPage').then((m) => ({ default: m.CatalogPage })),
);
const ProductPage = lazy(() =>
  import('./catalog/ProductPage').then((m) => ({ default: m.ProductPage })),
);
const CartPage = lazy(() => import('./cart/CartPage').then((m) => ({ default: m.CartPage })));
const MyOrdersPage = lazy(() =>
  import('./orders/MyOrdersPage').then((m) => ({ default: m.MyOrdersPage })),
);
const OrderPage = lazy(() => import('./orders/OrderPage').then((m) => ({ default: m.OrderPage })));
const NoAccessPage = lazy(() =>
  import('./shell/NoAccessPage').then((m) => ({ default: m.NoAccessPage })),
);

export function createRouter() {
  return createBrowserRouter([
    {
      element: <Shell />,
      children: [
        { index: true, element: <CatalogPage /> },
        { path: 'products/:id', element: <ProductPage /> },
        { path: 'cart', element: <CartPage /> },
        {
          path: 'orders',
          element: (
            <RequireRole role="user">
              <MyOrdersPage />
            </RequireRole>
          ),
        },
        {
          path: 'orders/:id',
          element: (
            <RequireRole role="user">
              <OrderPage />
            </RequireRole>
          ),
        },
        { path: 'no-access', element: <NoAccessPage /> },
        { path: '*', element: <Navigate to="/" replace /> },
      ],
    },
  ]);
}
