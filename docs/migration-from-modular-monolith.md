# From modular monolith to microservices

The previous version (`ddd-modulith-shop`) was one Spring Boot application with three Spring Modulith modules. This
version runs each module as its own service. Because the modules already had hexagonal boundaries and communicated
mostly by events, **the domain and most of each hexagon moved unchanged**; what changed is the plumbing around them.

## Mapping

| Modular monolith | Microservices | Change |
|---|---|---|
| `shared` module (OPEN) | `platform/shop-shared-kernel` library | package `com.example.platform.kernel` |
| Module API events (`orders.OrderPlaced`, …) | `platform/shop-event-contracts` | flat JSON fields (no `Money`), `eventId`, `occurredAt`, `partitionKey()` |
| `catalog` module | `catalog-service` | publishes price/discontinue events too; `ProductCatalog` open host service removed |
| `orders` module | `orders-service` | ACL to `ProductCatalog` replaced by a **local product replica**; new states `CONFIRMED`/`REJECTED` |
| `inventory` module | `inventory-service` | replies to orders (saga); all-or-nothing `StockAllocation` |
| `@ApplicationModuleListener` | `@KafkaListener` + `@KafkaHandler` | plus inbox for idempotency, DLT for poison messages |
| Event Publication Registry (in-process delivery) | Event Publication Registry + **Kafka externalization** | same outbox, now to a broker |
| One H2 database | Postgres per service | |
| `ApplicationModules.verify()`, `@ApplicationModuleTest` | `ArchitectureTests` + `@EmbeddedKafka` service tests | module boundaries are now process boundaries |
| `ApiExceptionHandler` in shared module | copied into each service's web adapter | services must not share web code |

## What each pattern replaced

| Problem in a distributed system | Monolith answer | Microservice answer |
|---|---|---|
| Orders needs product prices | in-process call to `ProductCatalog` | replica fed by events ([ADR-0005](adr/0005-local-product-replica.md)) |
| Reliable event delivery | registry + in-process listeners | registry + Kafka externalization ([ADR-0004](adr/0004-kafka-with-modulith-outbox.md)) |
| Duplicate delivery | in-process listeners retried on restart; idempotent domain logic | inbox table per consumer ([ADR-0007](adr/0007-idempotent-consumer-inbox.md)) |
| Shortage handling | not possible without a module cycle | choreographed saga ([ADR-0006](adr/0006-choreographed-reservation-saga.md)) |
| Event ordering | single JVM, sequential per listener | Kafka key = aggregate id |

## Trade-offs accepted

* More moving parts: broker, three databases, three deployments.
* Eventual consistency everywhere between services, including prices (replica lag).
* Contracts are now a versioned API; breaking changes need a migration plan.
* End-to-end tests need the whole system (smoke test) – each service's tests simulate its neighbours.

Splitting was cheap *because* the monolith was modular first. Without enforced module boundaries, the same move
would have started with untangling shared tables and cross-module calls.
