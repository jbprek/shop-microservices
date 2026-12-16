/**
 * Categories in tree order (parents before their children, siblings by name), each with its depth (0 at the top).
 *
 * @param {import('../core/models').Category[]} categories
 * @returns {{ category: import('../core/models').Category, depth: number }[]}
 */
export function flattenTree(categories) {
  const children = new Map();
  for (const category of categories) {
    const siblings = children.get(category.parentId) ?? [];
    siblings.push(category);
    children.set(category.parentId, siblings);
  }
  const result = [];
  const visit = (parentId, depth) => {
    for (const category of (children.get(parentId) ?? []).sort((a, b) =>
      a.name.localeCompare(b.name),
    )) {
      result.push({ category, depth });
      visit(category.id, depth + 1);
    }
  };
  visit(null, 0);
  return result;
}
