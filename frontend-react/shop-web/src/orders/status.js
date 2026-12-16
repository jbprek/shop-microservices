/** How customers read an order's status. */
export const STATUS_LABEL = {
  PLACED: 'Checking stock…',
  CONFIRMED: 'Confirmed',
  REJECTED: 'Not possible',
  CANCELLED: 'Cancelled',
  COMPLETED: 'Completed',
};

export const CANCELLABLE = new Set(['PLACED', 'CONFIRMED']);

/**
 * "2 × Mug, 1 × Tea +3 more"
 *
 * @param {import('../core/models').Order} order
 */
export function itemsOf(order) {
  const names = order.lines.map((line) => `${line.quantity} × ${line.productName}`);
  return names.length > 2
    ? `${names.slice(0, 2).join(', ')} +${names.length - 2} more`
    : names.join(', ');
}
