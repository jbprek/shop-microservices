# ADR-0015: Product listings are paged

**Status:** Accepted.

## Context

`GET /api/products` (with or without `categoryId`) returned every matching product as one JSON array. The catalog
grows without bound, so one request could load and serialize the whole table, and clients had no way to read the
result in parts. The order of the array was also undefined.

## Decision

* **Offset paging.** `GET /api/products?categoryId=…&page=0&size=20`: `page` is zero-based, `size` is 1–100,
  default 20. Values out of range give `400`.
* **Response envelope** instead of a bare array:
  `{ content, page, size, totalElements, totalPages, hasNext }`. A page past the end has an empty `content`.
* **Fixed, total order:** by `name`, then `id`. The unique `id` makes the order total, so a product is never on two
  pages or on none while the data does not change. An index `catalog_products (name, id)` backs it.
* **Framework-free paging types in the Shared Kernel.** `PageRequest` and `Page<T>` are plain Java records, so the
  ports (`ProductManagement.search`, `Products.findAll` / `findByCategoryIn`) page without depending on Spring Data.
  Only the persistence adapter translates them to Spring Data's `Pageable` / `Page`. The web adapter renders a
  `PageResponse` of its own, so the JSON contract does not follow changes of the kernel type.
* The unbounded `ProductManagement.findAll()` is removed; `search` with an empty query lists all products.

## Consequences

* **Breaking change** of the listing response (array → envelope). Callers read `content`; the smoke test does.
* Each listing runs a second `count` query for `totalElements`.
* Offset paging is not stable under concurrent inserts (an element can move to the next page) and gets slower for
  deep pages. Keyset (cursor) paging would fix both, at the cost of no random page access; not needed at this size.
* No client-chosen sort yet. Adding `sort` would need a whitelist of fields and an index for each.
* Other listings (categories, orders) are not paged yet; they can reuse `PageRequest` / `Page`.
