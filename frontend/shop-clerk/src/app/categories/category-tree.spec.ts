import { Category } from '../core/models';
import { flattenTree } from './category-tree';

const category = (id: string, name: string, parentId: string | null): Category => ({
  id,
  name,
  parentId,
  path: [],
  pathName: name,
});

describe('flattenTree', () => {
  it('lists parents before their children, siblings by name', () => {
    const nodes = flattenTree([
      category('mice', 'Mouse', 'periph'),
      category('home', 'Home', null),
      category('hw', 'Hardware', null),
      category('periph', 'Peripherals', 'hw'),
      category('kb', 'Keyboard', 'periph'),
    ]);

    expect(nodes.map((node) => `${node.depth}:${node.category.name}`)).toEqual([
      '0:Hardware',
      '1:Peripherals',
      '2:Keyboard',
      '2:Mouse',
      '0:Home',
    ]);
  });
});
