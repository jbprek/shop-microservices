# ADR-0013: Products belong to a leaf of a category tree

**Status:** Accepted

## Context

The catalog needs to group products for browsing and search, e.g. `Hardware > Peripherals > Input devices > Mouse`.
The depth differs between branches, so a fixed category/subcategory pair is too rigid. Clients need to show a
product's full path and to list everything under any node, e.g. all `Peripherals`.

## Decision

* **A tree of any depth, stored as an adjacency list.** `catalog_categories(id, name, parent_id)`; a root has no
  parent. `Category` is its own aggregate. A category's parent is fixed when it is created, so the tree cannot
  contain a cycle, and there is no move operation yet.
* **A product stores only its leaf category** (`catalog_products.category_id`, required). Ancestors are derived, not
  copied, so there is nothing to keep in sync.
* **Leaf only.** A product must be assigned to a category without children. To keep that true, a category with
  products cannot get children. An empty leaf can still be split further.
* **Paths and subtrees are computed in memory.** `CategoryHierarchy` is built from all categories once per use case
  and resolves `pathTo` (for the `categoryPath` / `categoryPathName` fields of the views) and `subtreeOf` (for
  `GET /api/products?categoryId=…`, which then runs one paged `category_id in (…)` query,
  [ADR-0015](0015-paged-product-listing.md)). This assumes there are few
  categories compared to products.
* **Catalog-only data.** Category, image URL and description are not added to the integration events
  ([ADR-0008](0008-shared-contracts-library.md)); orders and inventory do not need them.
* **Uniqueness of sibling names** (ignoring case) is checked by the application service. A PostgreSQL expression
  index would not run on the H2 database the tests use.

## Consequences

* + Any depth, no schema change to add levels; one indexed query per product search.
* + A product's path is always current: renaming or adding categories needs no product updates.
* − The whole category tree is read for every product view. If categories grow into the many thousands, cache the
  hierarchy or switch to a recursive CTE (`with recursive`) or a materialized path column.
* − Products cannot be filed directly on a category that has children; splitting a category that has products
  means moving them first (no API for that yet).
* − Two concurrent requests could create sibling categories with the same name, because uniqueness is not
  enforced by the database.

Alternatives considered: a fixed two-level category/subcategory (too rigid); nested sets or a materialized path (faster
subtree reads, but more complex writes and not needed at this size); a closure table (more storage and writes, same
reason).
