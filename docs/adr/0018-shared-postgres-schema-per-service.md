# ADR-0018: One Postgres instance locally, one schema and role per service

**Status:** Accepted. Refines the "own database" part of ADR-0001 for the local Compose stack.

## Context

Docker Compose ran three Postgres containers, one per service. "Database per service" is about **ownership** – no
service reads or writes another service's tables – not about the number of server processes. Three containers cost
memory and startup time on a developer machine and add nothing a local stack needs.

Table names repeat across services (`event_publication`, `inbox_processed_events`, `flyway_schema_history`), so the
services must be separated by namespace, not by table naming.

## Decision

One Postgres instance (`postgres`, database `shop`, host port 5433). `docker/postgres/init.sql` creates, per service,
a login role and a schema of the same name owned by that role (`catalog`, `orders`, `inventory`).

* Each service connects with its own role. Postgres' default `search_path` (`"$user", public`) makes its own schema
  the default, so Flyway, Hibernate and Spring Modulith use it without any schema configuration, and each schema
  has its own `flyway_schema_history`.
* A role has no `USAGE` on the other schemas and (Postgres 15+) cannot create objects in `public`, so a service
  cannot read another service's tables – the ownership rule is enforced by the database, not only by convention.
* The superuser (`postgres`) is for administration only.
* Tests are unaffected: they run on H2.

## Consequences

* + One container instead of three; less memory, faster startup.
* + Ownership still enforced by grants; a cross-schema query fails with `permission denied`.
* − Shared failure domain and resources: a runaway query or a full disk affects every service.
* − One Postgres version and configuration for all services.
* − `init.sql` runs only when the volume is created; adding a service means `docker compose down -v`.
* Way back: in production give each service its own instance (or managed database). Only the datasource URL and
  credentials change; the schemas and migrations stay as they are.
