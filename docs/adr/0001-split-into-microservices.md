# ADR-0001: Split the modular monolith into three services

**Status:** Accepted – supersedes the monolith's ADR-0001 (modular monolith with Spring Modulith)

## Context

The modular monolith enforced boundaries between catalog, orders and inventory. Now the contexts need to be deployed,
scaled and changed independently (different teams, different load profiles: catalog is read-heavy, inventory is
write-heavy at peak).

## Decision

One service per bounded context – **catalog-service**, **orders-service**, **inventory-service** – each with its own
PostgreSQL database and its own Kafka topic. Services communicate **only asynchronously through Kafka**. The code
stays in one repository (one Maven reactor) for convenience; nothing at runtime is shared except two small libraries
(ADR-0008).

## Consequences

* + Independent deployment, scaling and failure isolation (see architecture.md §5).
* + Each service is small enough to understand completely.
* − Operational cost: broker, three databases (locally three schemas in one instance, ADR-0018), three pipelines.
* − Eventual consistency between all contexts; distributed workflows need sagas (ADR-0006).
* − Debugging spans processes – distributed tracing becomes necessary in production.
