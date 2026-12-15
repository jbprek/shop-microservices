# ADR-0019: CSV import of catalog and stock, catalog first, through the use cases

**Status:** Accepted.

## Context

A new deployment needs initial data (category tree, products, stock levels), and later there are batch updates:
price lists, discontinued products, stock takes. The data belongs to two services, and they depend on each other:

* Products must reach orders (product replica) and inventory (stock tracking). This happens only through the
  catalog's events. Rows inserted with SQL would publish nothing.
* Inventory knows a product only after its `ProductRegistered` event has arrived, a short but unknown time after the
  catalog import. Stock files are keyed by SKU, which inventory did not keep.

## Decision

**Each service gets a CSV import endpoint that applies rows through its regular use cases.**

| Endpoint | Columns | Semantics |
|---|---|---|
| catalog `POST /api/imports/categories` | `path` (`Hardware > Peripherals > Mouse`) | creates the missing categories of each path |
| catalog `POST /api/imports/products` | `sku,name,price,currency,category[,imageUrl,description,status]` | upsert by SKU: register, change price, discontinue |
| inventory `POST /api/imports/stock` | `sku,onHand` | sets stock on hand to the counted quantity (absolute) |

* **Same rules, same events as the REST calls.** The import services call `ProductManagement`,
  `CategoryManagement` and `InventoryManagement`, so every change is validated by the domain and published through the
  outbox (ADR-0004).
* **One transaction per row.** The import services are not transactional themselves. A bad row is reported (row,
  key, message) and does not roll back or block the others; a large file never holds one long transaction. The price:
  a file is not applied all-or-nothing.
* **Idempotent.** Upserts by SKU and absolute stock counts: importing the same file again reports every row as
  `unchanged`. This makes retries safe.
* **Unsupported changes are warnings.** The catalog has no use case (and no event) to rename, re-describe or
  re-categorise a product, or to reactivate a discontinued one. Such differences are reported, not applied.
* **Inventory keeps the SKU** from `ProductRegistered` (migration `V2__stock_item_sku.sql`). Stock rows for SKUs it
  does not track yet are reported as `pending`, not failed.
* **Catalog first, then stock, as separate steps.** `scripts/import-data.sh <dir>` imports `categories*.csv`, then
  `products*.csv`, then `stock*.csv`, repeating the stock import while rows are pending (by default 30 × 2 s). It exits
  non-zero if any row failed or stayed pending.
* **Seeding on first deployment.** The one-shot Compose service `data-import` runs the script on `docker/import/`
  after the services start. It runs on every `up` but with `IMPORT_ONLY_IF_EMPTY=true`, so it does nothing once the
  catalog has products and never reverts later changes. Batch updates run the script from the host (or any CI job).

## Consequences

* + No second write path: imports cannot bypass invariants or forget to publish events.
* + Ordering between the services lives in one place (the script), not in the services.
* + Re-runnable after a partial failure; only the failed rows need fixing.
* − Row by row through REST and Kafka: fine for thousands of rows, not for millions. A bulk path (e.g. Spring Batch
  writing in chunks and publishing per chunk) would be the next step.
* − No all-or-nothing import of a file.
* − The import endpoints have no authentication, like the rest of the API. They must be protected before production.
* − The "only if empty" check looks at the catalog only. If the first run stops after the catalog step, finish it by
  running the script from the host.
