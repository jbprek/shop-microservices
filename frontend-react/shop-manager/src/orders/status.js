export const STATUS_LABEL = {
  PLACED: 'Placed',
  CONFIRMED: 'Confirmed',
  COMPLETED: 'Completed',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
};

export const STATUS_HINT = {
  PLACED: 'Waiting for the stock reservation',
  CONFIRMED: 'Stock reserved, ready to fulfil',
  COMPLETED: 'Fulfilled',
  REJECTED: 'Stock could not be reserved',
  CANCELLED: 'Cancelled by the customer or staff',
};

export const STATUS_COLOR = {
  PLACED: 'warning',
  CONFIRMED: 'info',
  COMPLETED: 'success',
  REJECTED: 'error',
  CANCELLED: 'default',
};
