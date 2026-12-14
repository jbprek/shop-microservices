# ADR-0016: Resilience: retries, timeouts and a bulkhead; no circuit breaker yet

**Status:** Accepted.

## Context

The usual resilience patterns are retry, time limiter, bulkhead, rate limiter and circuit breaker. Most of them
protect **synchronous calls to remote services**, and this system has none: services talk only through Kafka, with
an outbox on the producing side (ADR-0004) and an inbox plus dead-letter topics on the consuming side (ADR-0007).
The risks that do exist are:

* concurrent updates of one aggregate (optimistic locking with `@Version`), from HTTP and from Kafka listeners;
* the database: Hikari waited 30 s for a connection, and queries and transactions had no time limit;
* expensive listings that can take every database connection;
* Kafka records that fail permanently but were still retried, and publications that failed to reach Kafka and were
  resubmitted only on restart.

## Decision

Use what Spring Framework 7 and Spring Modulith already provide; no new dependency.

| Pattern | Decision |
|---|---|
| **Retry: HTTP** | `@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25, multiplier = 2)` on the mutating controller methods (`@EnableResilientMethods`). It sits on the **driving adapter**, outside the transaction, so each attempt runs the use case in a new transaction. On the application service it would retry inside a transaction that is already rollback-only when the service is called from a Kafka listener. After the last attempt: `409 Conflict`. |
| **Retry: Kafka** | `DefaultErrorHandler` with `ExponentialBackOffWithMaxRetries(4)`: 1 s, 2 s, 4 s, 8 s, each a new listener transaction, then the dead-letter topic. `DomainException`, `ResourceNotFoundException` and `IllegalArgumentException` are **not retried**, because a retry cannot fix them. |
| **Retry: outbox** | `OutboxResubmission` (`@Scheduled`, every minute) resubmits failed event publications older than one minute through `IncompleteEventPublications`. Publications stuck in progress are marked failed after 5 minutes (`spring.modulith.events.staleness.*`). The Kafka producer gives up after `delivery.timeout.ms` = 30 s instead of 2 min. Consumers deduplicate with their inbox. |
| **Time limiter** | Timeouts at the source, which cancel the actual work: `spring.transaction.default-timeout: 10s` (also caps each query) and Hikari `connection-timeout: 2000` ms. A Resilience4j `TimeLimiter` only works on `CompletableFuture`s and cannot stop a blocking JDBC call. |
| **Bulkhead** | `@ConcurrencyLimit(limitString = "${shop.bulkhead.product-search:8}", policy = REJECT)` on `ProductCatalogService.search`, below the connection pool size (10). Rejected calls get `503` with `Retry-After: 1` instead of queueing for connections. Services are already isolated from each other: separate databases, and Kafka consumers on their own threads. |
| **Rate limiter** | Not in the services. A limiter inside one instance is global, not per client, and multiplies with the number of instances. Per-client limits belong in a gateway (e.g. Spring Cloud Gateway `RequestRateLimiter` with Redis), which is not part of this example yet. |
| **Circuit breaker** | Not now: there is no synchronous dependency to break. Kafka is already behind the outbox, so no request waits for it. Add one together with the first synchronous outbound adapter (e.g. a payment provider): Resilience4j `@CircuitBreaker` + `@Retry` on the **secondary adapter** that implements the `port.out` interface, with a fallback that throws a `DomainException`. The domain stays free of it. |

## Consequences

* Lost updates and spurious `500`s under concurrent writes become rare; persistent conflicts surface as `409`.
* A poison or invalid record reaches the dead-letter topic within moments instead of after all retries; a
  temporary failure gets about 15 s to recover before it is dead-lettered.
* Kafka outages heal without a restart; events can arrive late but are never lost.
* No transaction holds a connection for more than 10 s, so a slow query cannot exhaust the pool.
* `@Retryable` and `@ConcurrencyLimit` are proxy-based: they do not apply to calls inside the same class, and the
  controllers are now proxies.
* Retry and limit values are in code and `application.yml`; Resilience4j would add metrics per pattern. Take that
  step when a circuit breaker or rate limiter is actually needed.
* Tests: `ConcurrentUpdateIntegrationTests` (inventory; fails without `@Retryable`) and
  `OrdersServiceIntegrationTests.permanentFailuresAreDeadLetteredWithoutRetries`.
