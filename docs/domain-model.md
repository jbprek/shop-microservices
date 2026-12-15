# Domain model

## Ubiquitous language

| Term | Service | Meaning |
|---|---|---|
| **Product** | catalog | Something we sell: SKU, name, list price, leaf category, image URL, description, active/discontinued |
| **Category** | catalog | A node in the category tree, e.g. `Mouse` in `Hardware > Peripherals > Input devices > Mouse` |
| **Root / leaf category** | catalog | A category without a parent / without children. Products belong to leaf categories only |
| **Category path** | catalog | The categories from the root down to a category, shown as `Hardware > Peripherals > Mouse` |
| **Product replica** | orders | Orders' local, eventually consistent copy of name, price and orderability |
| **Order** | orders | A customer's request for products, with prices captured at placement |
| **Placed / Confirmed / Rejected** | orders | Waiting for stock / stock reserved / stock missing |
| **Stock item** | inventory | Stock of one product: on hand, reserved, available |
| **Reservation** | inventory | Units of a stock item set aside for one order |
| **Allocation** | inventory | Reserving all lines of an order at once – or none |

## jMolecules building blocks

Building blocks are marked with jMolecules **annotations**, not by implementing its types
([ADR-0012](adr/0012-lombok-and-jmolecules-annotations.md)).

| Concept | Annotation | Examples |
|---|---|---|
| Aggregate root | `@AggregateRoot`, id field `@Identity` | `Product`, `Category`, `Order`, `StockItem` |
| Entity | `@Entity`, id field `@Identity` | `OrderLine` |
| Identifier | `@ValueObject` (a record wrapping a UUID) | `ProductId`, `CategoryId`, `OrderId`, `OrderLineId`, `StockItemId` |
| Value object | `@ValueObject` | `Money`, `Sku`, `ImageUrl`, `Quantity`, `CustomerId`, `ProductRef`, `PricedItem` |
| Repository | `@Repository` (on the secondary port) | `Products`, `Categories`, `Orders`, `StockItems` |
| Domain service | `@Service` | `StockAllocation` |
| Domain / integration event | `@DomainEvent` (each record also implements `IntegrationEvent`) | all contract events |

`@Entity`, `@Repository` and `@Service` are the jMolecules ones (`org.jmolecules.ddd.annotation`), not JPA's or
Spring's.

Aggregates record **integration events** directly (from the contracts library) – see
[ADR-0008](adr/0008-shared-contracts-library.md) for why there is no separate internal event layer.

## Product (catalog-service)

Invariants: non-blank name (≤ 200), SKU format `[A-Z0-9-]{3,32}` and unique, price present; a discontinued product
cannot be repriced; discontinuing is idempotent.

Every product belongs to exactly one **leaf** category, referenced by `CategoryId`. Only that leaf is stored, e.g.
`Mouse`; its ancestors come from the category tree. The application service checks that the category exists and has no
children, because the aggregate cannot see the tree. Image URL (absolute `http`/`https`, ≤ 2048) and description
(≤ 4000) are optional and set at registration only.

| Behaviour | Event (only if state changed) |
|---|---|
| `register` | `ProductRegistered` (full state) |
| `changePrice` | `ProductPriceChanged` |
| `discontinue` | `ProductDiscontinued` |

Category, image URL and description stay inside the catalog: the events carry no catalog-only data (see
[ADR-0013](adr/0013-category-tree.md)).

## Category and CategoryHierarchy (catalog-service)

`Category` is a node of a tree of any depth: `id`, `name`, `parentId` (`null` for a root). Created with
`Category.root(name)` or `Category.childOf(parent, name)`; the parent never changes, so the tree cannot contain a
cycle.

```mermaid
flowchart TD
    H[Hardware] --> P[Peripherals]
    P --> I[Input devices]
    I --> M[Mouse]
    I --> K[Keyboard]
    P --> MO[Monitors]
    S[Software]
```

Invariants:

* non-blank name (≤ 100), unique among its siblings ignoring case (checked by the application service);
* products sit on leaf categories only. To keep that true, a category that already has products cannot get
  children. An empty leaf can still be split further.

`CategoryHierarchy` is a read-only view of the whole tree, built from all categories once per use case. It is not an
aggregate:

* `pathTo(id)` gives the categories from the root down to `id`. The views show it as `categoryPath` (id + name per
  step) and `categoryPathName` (`Hardware > Peripherals > Input devices > Mouse`).
* `subtreeOf(id)` gives `id` and every category below it. `GET /api/products?categoryId=…` uses it, so searching
  `Peripherals` also finds products in `Mouse`. The result is paged
  ([ADR-0015](adr/0015-paged-product-listing.md)).
* `isLeaf(id)` tells whether a category has no children.

## Order (orders-service)

Invariants: 1–50 lines, each product once (duplicates consolidated), single currency, total = Σ line totals,
captured prices immutable. Only orderable products from the replica can be ordered.

```mermaid
stateDiagram-v2
    [*] --> PLACED: place()
    PLACED --> CONFIRMED: confirm() ← StockReserved
    PLACED --> REJECTED: reject() ← StockReservationFailed
    PLACED --> CANCELLED: cancel()
    CONFIRMED --> CANCELLED: cancel()
    CONFIRMED --> COMPLETED: complete()
    REJECTED --> [*]
    CANCELLED --> [*]
    COMPLETED --> [*]
```

Saga replies for an order no longer `PLACED` (e.g. cancelled meanwhile) are ignored (`isAwaitingStock()`).
Inventory releases the stock because it also receives `OrderCancelled`.

## StockItem and StockAllocation (inventory-service)

`StockItem` invariants: `0 ≤ reserved ≤ onHand`; one reservation per order (re-reserving is a no-op); releasing
unknown reservations is a no-op. A stock item keeps the product's SKU from `ProductRegistered`.
`receive(quantity)` adds goods; `recount(counted)` sets `onHand` to a stock-take count (idempotent, used by the stock
import) and is rejected below `reserved`.

`StockAllocation.allocate(orderId, lines, now)` – a domain service because the rule spans aggregates:

* every line can be reserved → reserve all, outcome `StockReserved`;
* otherwise → reserve nothing, outcome `StockReservationFailed` listing each shortage.

Unknown products count as zero stock, so an order for them is rejected rather than failing the consumer.

## Cross-aggregate and cross-service references

Always by identity: `OrderLine.product` is a `ProductRef(UUID)`; `Product.categoryId` and `Category.parentId` are
`CategoryId`s; reservations are keyed by order `UUID`.
Across services identities are UUIDs generated by the owning service.
