# Architecture

## 1. Service landscape

| Service | Bounded context | Owns (database) | Publishes (topic) | Consumes |
|---|---|---|---|---|
| **catalog-service** | Product Catalog | products, category tree | `shop.catalog.products.v1` | – |
| **orders-service** | Ordering | orders, order lines, **product replica** | `shop.orders.orders.v1` | catalog products, inventory reservations |
| **inventory-service** | Inventory | stock items, reservations | `shop.inventory.reservations.v1` | catalog products, orders |

Rules that hold for every service:

* **Database per service.** No service reads another service's tables. Locally the services share one Postgres
  instance, but each owns its own schema and login role and has no grants on the others
  ([ADR-0018](adr/0018-shared-postgres-schema-per-service.md)). In production each would typically get its own
  instance; only the datasource URL changes.
* **One owned topic per service.** Only the owner writes it; anybody may read it.
* **One entry point.** Clients call the API gateway (Spring Cloud Gateway WebMVC, port 9090), which routes by path to the services it finds in
  Eureka and handles rate limiting, CORS and correlation ids. Services stay reachable directly for debugging
  ([ADR-0020](adr/0020-gateway-and-discovery.md)).
* **No synchronous calls between services.** All collaboration goes through events, so each service stays available
  when the others are down (see §5).
* **Independent deployability.** Services share only small libraries (shared kernel, event contracts, the Avro
  wire format `shop-event-avro`, the startup settings check `shop-config-check` and the security setup
  `shop-security`), versioned with the repository ([ADR-0008](adr/0008-shared-contracts-library.md)).
* **One image, every environment.** dev, preprod and prod differ only in the Spring profile, env vars and secret
  files; a missing setting stops startup ([ADR-0022](adr/0022-environments-and-configuration.md),
  [configuration.md](configuration.md)).
* **Tokens checked twice.** Keycloak issues JWTs with the roles user, clerk, manager and superuser. The gateway lets
  only valid tokens through, except for browsing the catalog. Each service checks the roles again for its own
  endpoints, so it is protected when called directly. A customer is the token's subject and sees only their own
  orders ([ADR-0023](adr/0023-authentication-and-authorization.md)).
* **Data import through the use cases.** CSV imports (initial load, batch updates) call the same use cases as the
  REST API, so they publish the same events; stock is imported after the catalog
  ([ADR-0019](adr/0019-csv-data-import.md)).
* **Virtual threads everywhere.** Requests, async tasks, schedulers and Kafka listeners run on virtual threads;
  concurrency is bounded explicitly by the connection pool, the bulkhead and an executor limit
  ([ADR-0021](adr/0021-virtual-threads.md)).
* **Avro contracts in Schema Registry.** Events travel as Avro; their schemas are registered by the `kafka-init`
  container, which also creates every topic and dead-letter topic before the services start
  ([ADR-0017](adr/0017-avro-schema-registry.md)).

## 2. Context map

```mermaid
flowchart LR
    catalog[Product Catalog<br/><i>upstream</i>]
    orders[Orders]
    inventory[Inventory]

    catalog -- "Published Language: product events<br/>(event-carried state transfer)" --> orders
    catalog -- "ProductRegistered" --> inventory
    orders -- "OrderPlaced / OrderCancelled" --> inventory
    inventory -- "StockReserved / StockReservationFailed" --> orders
```

| Relationship | Pattern |
|---|---|
| Catalog → Orders | **Published Language** + **event-carried state transfer**: orders keeps a local **replica** of name/price/orderable ([ADR-0005](adr/0005-local-product-replica.md)). The listener acts as the anti-corruption layer. |
| Catalog → Inventory | Published Language; inventory only needs to know that a product exists. |
| Orders ↔ Inventory | **Choreographed saga**: request event (`OrderPlaced`) and reply events (`StockReserved` / `StockReservationFailed`) ([ADR-0006](adr/0006-choreographed-reservation-saga.md)). |
| All | **Shared Kernel** library: `Money`, base exceptions and the `Page` / `PageRequest` paging types only. |

In the monolith, inventory could not reply to orders because the module graph had to stay acyclic. Between services
the coupling is through topics, not code, so the reply closes the loop: orders now end up `CONFIRMED` or `REJECTED`.

## 3. Inside a service: hexagonal architecture

```mermaid
flowchart LR
    subgraph in [Primary adapters]
      web["adapter.in.web<br/>REST + OpenAPI<br/>+ CSV import"]
      msg["adapter.in.messaging<br/>@KafkaListener + inbox"]
    end
    subgraph hex [Hexagon]
      pin[port.in<br/>use cases + DTOs]
      app[application<br/>services, transactions]
      dom[domain<br/>aggregates, VOs,<br/>domain services]
      pout[port.out<br/>repositories]
    end
    subgraph out [Secondary adapters]
      jpa[adapter.out.persistence<br/>JPA]
      pub[adapter.out.messaging<br/>outbox → Kafka routing]
    end
    web --> pin
    msg --> pin
    app -. implements .-> pin
    app --> dom
    app --> pout
    jpa -. implements .-> pout
    app -- "ApplicationEventPublisher" --> pub
```

The application core never sees Kafka: it publishes integration events with Spring's `ApplicationEventPublisher`;
the Event Publication Registry persists them and the externalization configuration in `adapter.out.messaging`
routes them to the topic. Incoming events are translated by `adapter.in.messaging` into calls on primary ports,
exactly like REST requests.

Verified per service by `ArchitectureTests`:

| Rule | Checks |
|---|---|
| jMolecules hexagonal, `SEMI_STRICT` | primary side uses DTOs only; core never depends on adapters |
| jMolecules DDD | aggregates reference each other by id; entities stay in their aggregate |
| domain is framework-free | no Spring, JPA, Kafka, Jackson, Swagger in `..domain..` |
| Kafka confined | only `..adapter..messaging..` uses Kafka APIs |
| OpenAPI confined | only `..web..` uses Swagger/springdoc |

## 4. Consistency model

```mermaid
flowchart LR
    subgraph producer [Producing service – one DB transaction]
      A[aggregate change] --- B[event_publication row]
    end
    B -- "after commit, async;<br/>retried until acknowledged" --> K{{Kafka}}
    K -- at least once --> L
    subgraph consumer [Consuming service – one DB transaction]
      L[inbox check<br/>inbox_processed_events] --- M[use case + own events in outbox]
    end
```

* **Inside a service:** strong consistency, one local transaction per use case.
* **Between services:** eventual consistency. A change and the event announcing it are committed atomically
  (outbox). The event reaches Kafka *at least once*. The consumer records the event id in the same transaction as
  its reaction (inbox), so it acts *effectively once*.
* **Ordering:** message key = aggregate id ⇒ all events of one product/order are in one partition and consumed in
  order (e.g. `OrderCancelled` never overtakes `OrderPlaced`).
* **Stale reads are expected:** the product replica in orders may lag the catalog by milliseconds to seconds; the
  order captures whatever price the replica had. That is a business decision documented in ADR-0005.

## 5. Failure scenarios

| What fails | Effect | Recovery |
|---|---|---|
| Kafka down | APIs keep working; events accumulate as failed publications | `OutboxResubmission` resubmits them every minute; also on restart |
| Schema Registry down | Sends and receives fail once a schema is not cached yet; publications fail and are retried | Resubmitted / redelivered once it is back |
| Event without a registered schema | Send fails (`auto.register.schemas: false`), publication marked failed | Add the `.avsc`, rerun `kafka-init` |
| catalog-service down | Orders can still be placed (replica); no new products/prices | Catches up from its topic when back |
| inventory-service down | Orders stay `PLACED` | Consumes the backlog when back; orders get confirmed/rejected |
| orders-service down | Inventory replies wait in Kafka | Consumed on restart |
| Consumer crashes after DB commit, before offset commit | Event redelivered | Inbox skips it |
| Poison message / persistent bug | Up to 4 retries with exponential backoff, then `<topic>.<service>-dlt`; business-rule and not-found failures go there at once | Fix, then replay from the DLT |
| Database slow or unreachable | Requests fail after 2 s waiting for a connection; no transaction runs longer than 10 s | Recovers by itself; Kafka records are retried, publications resubmitted |
| Eureka down | The gateway keeps routing with its cached registry; services retry registration | New or moved instances are seen once it is back |
| Redis down | The gateway's rate limiter lets every request through (fail open) | Limits apply again once it is back |
| A service instance starting, DOWN or stopped | Not routed while starting or DOWN; a stopped instance may get requests for up to ~15 s (lease expiry + registry fetch) | Gateway answers `503` with `Retry-After` meanwhile; clients retry |
| One client sends too many requests | Gateway answers `429` (20/s, burst 40 per client IP); `X-RateLimit-Remaining` on every response | Client backs off |
| Too many concurrent product listings | Listings beyond `shop.bulkhead.product-search` get `503` + `Retry-After` | Client retries; writes and event processing keep their connections |
| Two orders reserve the same product concurrently | Optimistic locking conflict in one transaction | Retried by the error handler; inbox entry rolled back with it |
| Two HTTP requests change the same aggregate concurrently | Optimistic locking conflict | `@Retryable` on the controller retries up to 3× in a new transaction; then `409` |

## 6. What deliberately is *not* here (yet)

* **Circuit breakers, time limiters** – no service calls another synchronously, so there is nothing to break or
  time-limit ([ADR-0016](adr/0016-resilience.md)). Per-client rate limiting is done by the gateway (ADR-0020).
* **Kubernetes manifests** – Compose only. Each service already exposes liveness/readiness probes
  (`/actuator/health/liveness`, `/actuator/health/readiness`).
* **Authentication, tracing, metrics export** – out of scope for the example.
