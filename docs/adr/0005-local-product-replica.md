# ADR-0005: Orders keeps a local product replica instead of calling the catalog

**Status:** Accepted

## Context

To place an order, orders needs each product's name, current price and whether it can still be ordered. In the
monolith this was an in-process call. Across services, a synchronous HTTP call would make ordering unavailable
whenever the catalog is down or slow, and add latency to every order.

## Decision

**Event-carried state transfer.** Catalog events carry the state consumers need (`ProductRegistered` has name,
price, currency). Orders maintains `product_replicas` (productId, name, price, currency, orderable), updated by
`CatalogEventsListener` → `ProductCatalogSync` port → `ProductReplicaService`. `OrderService` prices orders from the
replica via the `ProductReplicas` secondary port.

## Consequences

* + Placing an order has no runtime dependency on the catalog service.
* + The listener is the anti-corruption layer: catalog concepts are translated into orders' own `ProductReplica`.
* − **Staleness:** a price change takes effect for new orders once the event is consumed (typically sub-second). The
  business accepts that the price shown/charged is the one known to orders at placement time.
* − A just-registered product may be "unknown" to orders for a moment (`422 Unknown product`).
* − Storage duplication (small).

Alternative kept in mind: synchronous REST with timeout, retry and circuit breaker (Resilience4j) – simpler data
flow, but couples availability. Could be added as a fallback for replica misses.
