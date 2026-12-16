import { Category } from '../core/models';

export interface CategoryNode {
  category: Category;
  depth: number;
}

/** Categories in tree order (parents before their children, siblings by name), each with its depth. */
export function flattenTree(categories: Category[]): CategoryNode[] {
  const children = new Map<string | null, Category[]>();
  for (const category of categories) {
    const siblings = children.get(category.parentId) ?? [];
    siblings.push(category);
    children.set(category.parentId, siblings);
  }
  const result: CategoryNode[] = [];
  const visit = (parentId: string | null, depth: number) => {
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
