# ADR-0007: Idempotent consumers with an inbox table, retries and per-service dead-letter topics

**Status:** Accepted

## Context

Kafka plus the outbox deliver at least once: duplicates occur after rebalances, producer resubmission, or when the
database commit succeeded but the offset commit did not. Some handlers are naturally idempotent (reserve for the same
order twice), others are not (an old `ProductRegistered` redelivered after a `ProductPriceChanged` would reset the
price).

## Decision

* Every integration event carries a unique `eventId`.
* Each consuming service has an **inbox table** `inbox_processed_events(event_id PK, event_type, processed_at)`.
  `IdempotentConsumer.firstDelivery(event)` (propagation `MANDATORY`) checks and inserts the id **in the same
  transaction** as the handling; concurrent duplicates fail on the primary key and are retried, then skipped.
* `DefaultErrorHandler`: retries, then `DeadLetterPublishingRecoverer` to `<topic>.<service>-dlt`.
  Deserialization errors go there directly (`ErrorHandlingDeserializer`). The retry policy (exponential backoff,
  permanent failures not retried) is in [ADR-0016](0016-resilience.md).
* Handlers are still written to be naturally idempotent where cheap – defence in depth.

## Consequences

* + Effectively-once processing per consumer.
* + Poison messages never block a partition; dead letters are attributable to one service.
* − The inbox grows; prune entries older than the topic's retention in production.
* − Code duplicated in orders and inventory (ADR-0002 accepts this).
