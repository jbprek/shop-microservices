/** JSON shapes of the shop's REST APIs (see the services' OpenAPI documents). */

export interface CategoryRef {
  id: string;
  name: string;
}

export interface Category {
  id: string;
  name: string;
  parentId: string | null;
  path: CategoryRef[];
  pathName: string;
}

export type ProductStatus = 'ACTIVE' | 'DISCONTINUED';

export interface Product {
  id: string;
  sku: string;
  name: string;
  price: number;
  currency: string;
  status: ProductStatus;
  categoryId: string;
  categoryPath: CategoryRef[];
  categoryPathName: string;
  imageUrl: string | null;
  description: string | null;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export type OrderStatus = 'PLACED' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED' | 'COMPLETED';

export interface OrderLine {
  productId: string;
  productName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface Order {
  id: string;
  customerId: string;
  customerName: string | null;
  status: OrderStatus;
  lines: OrderLine[];
  total: number;
  currency: string;
  placedAt: string;
  closedAt: string | null;
  closingReason: string | null;
}

/** RFC 9457 problem detail, the error body of every API. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
}

/** Stock of one product (inventory service). */
export interface Stock {
  productId: string;
  sku: string;
  onHand: number;
  reserved: number;
  available: number;
}
