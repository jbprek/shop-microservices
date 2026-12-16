import { OrderStatus } from '../core/models';

export const STATUSES: OrderStatus[] = [
  'PLACED',
  'CONFIRMED',
  'COMPLETED',
  'REJECTED',
  'CANCELLED',
];

export const STATUS_LABEL: Record<OrderStatus, string> = {
  PLACED: 'Placed',
  CONFIRMED: 'Confirmed',
  COMPLETED: 'Completed',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
};

export const STATUS_HINT: Record<OrderStatus, string> = {
  PLACED: 'Waiting for the stock reservation',
  CONFIRMED: 'Stock reserved, ready to fulfil',
  COMPLETED: 'Fulfilled',
  REJECTED: 'Stock could not be reserved',
  CANCELLED: 'Cancelled by the customer or staff',
};

export const STATUS_ICON: Record<OrderStatus, string> = {
  PLACED: 'hourglass_top',
  CONFIRMED: 'task_alt',
  COMPLETED: 'done_all',
  REJECTED: 'report',
  CANCELLED: 'cancel',
};
