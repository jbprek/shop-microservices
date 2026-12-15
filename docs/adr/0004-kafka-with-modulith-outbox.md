# ADR-0004: Kafka, fed by Spring Modulith's Event Publication Registry (outbox)

**Status:** Accepted

## Context

A state change and the event announcing it must not diverge (dual-write problem): saving the order and then sending
to Kafka can fail in between, in either order.

## Decision

* **Broker:** Kafka (KRaft). Per-aggregate ordering through message keys, replayable log, consumer groups.
* **Outbox:** application services publish integration events with `ApplicationEventPublisher` inside their
  transaction. Spring Modulith's **Event Publication Registry** (JPA) persists them in `event_publication` atomically
  with the business change.
* **Relay:** `spring-modulith-events-kafka` externalizes them after commit. Selection and routing are explicit
  (`EventExternalizationConfiguration`: all `IntegrationEvent`s → the service's topic, key = `partitionKey()`).
* Producer: JSON values (`JacksonJsonSerializer`, type header), `acks=all`, idempotence enabled. *(Values are Avro
  since [ADR-0017](0017-avro-schema-registry.md).)*
* Incomplete publications are resubmitted on restart.

Alternatives considered: Debezium CDC on an outbox table (more infrastructure, best throughput), hand-written outbox
poller (more code), Kafka transactions (do not cover the database).

## Consequences

* + No dual write; events are never lost once the business transaction commits.
* + The core stays unaware of Kafka.
* − At-least-once delivery ⇒ consumers must be idempotent (ADR-0007).
* − Retries happen on restart, not continuously. If that is not enough, switch the externalization to Namastack
  Outbox or JobRunr (supported by Spring Modulith 2.1), or add a scheduled job over `IncompleteEventPublications`.
