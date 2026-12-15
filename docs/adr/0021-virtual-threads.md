# ADR-0021: Virtual threads in the gateway and the services

**Status:** Accepted.

## Context

Every JVM component is a blocking Spring MVC application: the three services and, since its move from WebFlux, the
API gateway (ADR-0020). On platform threads, concurrency is capped by thread pools: Tomcat's 200 request threads, an
8-thread pool for `@Async`, and one thread per Kafka listener. A thread blocked on the database, Kafka or a proxied
call holds about 1 MB of stack and a pool slot while it waits. The project runs on Java 25, where virtual threads are
mature and no longer pinned by `synchronized` (JEP 491).

## Decision

`spring.threads.virtual.enabled: true` in the gateway and all services. Spring Boot then runs on virtual threads:

* Tomcat requests (thread names `tomcat-handler-N`);
* `@Async` through `applicationTaskExecutor`, which includes Spring Modulith's externalization of events to Kafka;
* `@Scheduled` (`OutboxResubmission`);
* the Kafka listener containers (`kafka-N`).

The thread pools no longer bound concurrency, so the real limits are set explicitly:

* **`spring.task.execution.simple.concurrency-limit: 8`** in the services. Each event externalization needs a
  database connection, and a bulk import publishes hundreds of events at once. Without a limit they would compete for
  the 10 Hikari connections and fail after the 2 s connection timeout. 8 matches the previous pool size.
* The **Hikari pool** (10 connections, 2 s timeout) limits database work, as before.
* The **bulkhead** on product search (`@ConcurrencyLimit`, ADR-0016) keeps listings from taking every connection.
  It matters more now: Tomcat's 200 threads used to be an implicit limit.
* **Kafka listener concurrency** is still one consumer per container and partition assignment; virtual threads change
  only the thread type.
* In the gateway, the per-client **rate limit** bounds what a single client can start.

## Consequences

* + Waiting costs no platform thread: the gateway can hold many slow proxied requests, and services don't run out of
  request threads while the database is slow.
* + One programming model everywhere: blocking code, no reactive types.
* − Limits must be explicit; an unbounded executor is now really unbounded. New `@Async` work, or a new executor,
  must say how much concurrency the resources behind it can take.
* − Thread-local caches per thread (e.g. some pooled buffers) lose their effect with one thread per task. Nothing in
  this project relies on them.
* Turning it off: `spring.threads.virtual.enabled=false` (e.g. `SPRING_THREADS_VIRTUAL_ENABLED=false` in Compose)
  restores the platform thread pools; nothing else depends on it.
