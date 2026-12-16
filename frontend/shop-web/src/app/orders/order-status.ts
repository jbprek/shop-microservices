import { OrderStatus } from '../core/models';

/** How customers read an order's status. */
export const STATUS_LABEL: Record<OrderStatus, string> = {
  PLACED: 'Checking stock…',
  CONFIRMED: 'Confirmed',
  REJECTED: 'Not possible',
  CANCELLED: 'Cancelled',
  COMPLETED: 'Completed',
};

export const CANCELLABLE: ReadonlySet<OrderStatus> = new Set<OrderStatus>(['PLACED', 'CONFIRMED']);
