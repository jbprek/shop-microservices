import { queryOf } from './query';

describe('queryOf', () => {
  it('reads the filters from the URL', () => {
    expect(queryOf(new URLSearchParams('status=CONFIRMED&customer=ali&page=2&size=50'))).toEqual({
      status: 'CONFIRMED',
      customer: 'ali',
      page: 2,
      size: 50,
    });
  });

  it('falls back to defaults for missing or invalid values', () => {
    expect(queryOf(new URLSearchParams('status=LOST&page=-3&size=7'))).toEqual({
      status: null,
      customer: null,
      page: 0,
      size: 20,
    });
  });
});
