import { level } from './stock-page';

describe('stock level', () => {
  it('flags products that are out of stock or running low', () => {
    expect(level(0)).toBe('out');
    expect(level(-1)).toBe('out');
    expect(level(5)).toBe('low');
    expect(level(6)).toBe('');
  });
});
