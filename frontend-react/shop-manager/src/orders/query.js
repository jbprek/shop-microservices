import { ORDER_PAGE_SIZES, ORDER_STATUSES } from '../core/api';

/**
 * Reads the search from the URL, so filters survive a reload and can be linked to. Invalid values fall back.
 *
 * @param {URLSearchParams} params
 * @returns {Required<import('../core/api').OrderQuery>}
 */
export function queryOf(params) {
  const status = params.get('status');
  const size = Number(params.get('size'));
  return {
    status: ORDER_STATUSES.includes(status) ? status : null,
    customer: params.get('customer'),
    page: Math.max(0, Number(params.get('page')) || 0),
    size: ORDER_PAGE_SIZES.includes(size) ? size : ORDER_PAGE_SIZES[0],
  };
}
