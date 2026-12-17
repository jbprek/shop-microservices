/** At or below this many available units a product counts as running low. */
export const LOW_STOCK = 5;

/**
 * @param {number} available
 * @returns {'out' | 'low' | 'ok'}
 */
export function level(available) {
  return available <= 0 ? 'out' : available <= LOW_STOCK ? 'low' : 'ok';
}
