export const categories = [
  { id: 'hw', name: 'Hardware', parentId: null, path: [], pathName: 'Hardware' },
  { id: 'mouse', name: 'Mouse', parentId: 'hw', path: [], pathName: 'Hardware > Mouse' },
];

export const mouse = {
  id: 'p1',
  sku: 'MOUSE-1',
  name: 'Optical mouse',
  price: 19.9,
  currency: 'EUR',
  status: 'ACTIVE',
  categoryId: 'mouse',
  categoryPath: [],
  categoryPathName: 'Hardware > Mouse',
  imageUrl: null,
  description: null,
};

export function page(content, overrides = {}) {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
    hasNext: false,
    ...overrides,
  };
}
