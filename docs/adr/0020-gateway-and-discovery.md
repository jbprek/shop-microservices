# ADR-0020: API gateway (Spring Cloud Gateway) with Eureka discovery

**Status:** Accepted. Completes the rate-limiting part of ADR-0016.

## Context

Clients addressed each service directly (8081-8083) and needed to know which service owns which path. Edge concerns
had no home: per-client rate limiting (deferred in ADR-0016), CORS for browser clients, a correlation id to follow a
request through the logs, and one place for the API documentation. Each service had its own Swagger UI.

The services never call each other over HTTP; they collaborate through Kafka. A registry is therefore needed only
for the way in, from the gateway to the services.

## Decision

* **`infrastructure/api-gateway`**: Spring Cloud Gateway **Server WebFlux** (Spring Cloud 2025.1, which supports
  Boot 4.1), on port 8080. It routes by API path, so clients see one API:
  * `/api/products/**`, `/api/categories/**`, `/api/imports/{categories,products}` → `lb://catalog-service`
  * `/api/orders/**` → `lb://orders-service`
  * `/api/inventory/**`, `/api/imports/stock` → `lb://inventory-service`
  * `/<service>/v3/api-docs` → that service's OpenAPI document, for **one Swagger UI** at `/swagger-ui.html` with a
    dropdown per service. The services publish the relative server `/`, so "Try it out" works through the gateway and
    directly.
* **Rate limiting:** `RequestRateLimiter` on every route, keyed by client IP (`X-Forwarded-For` is not trusted).
  `RedisRateLimiter` keeps token buckets in Redis, so the limit holds across gateway instances. Defaults are 20
  requests/s with a burst of 40 (`shop.rate-limit.*`). Over the limit, the gateway answers `429` with
  `X-RateLimit-*` headers.
* **Correlation id:** `CorrelationIdFilter` keeps a well-formed `X-Request-Id` from the client or generates one,
  passes it to the service, returns it, and logs each request with it.
* **CORS** is configured once in the gateway (`GATEWAY_CORS_ALLOWED_ORIGINS`).
* **`infrastructure/discovery-server`**: a standalone Eureka server on port 8761. The services register with it and
  do not fetch the registry. Their actuator health decides their status: while starting, or when DOWN, an instance
  gets no traffic. The intervals are tuned to seconds (registration, status updates, eviction, the gateway's registry
  fetch), so the system is routable about 15 s after start.
* The services keep their own ports for debugging and for `scripts/import-data.sh`; the smoke test goes through the
  gateway.

### Why Eureka at all

Docker Compose and Kubernetes already resolve service names through DNS. Eureka adds client-side load balancing
across the instances of a service, health-based routing, and a live view of what is running (dashboard), all
independent of the platform. On Kubernetes, Spring Cloud Kubernetes discovery (or plain Services) would replace it,
and only the gateway's discovery dependency would change: routes stay `lb://<service>`.

### Why WebFlux

It is the original gateway with the most complete filter set, including the Redis rate limiter. It is reactive
(Netty), unlike the servlet services, but the gateway contains almost no code of its own.

## Consequences

* + One entry point and one API; clients no longer know the service layout.
* + Edge concerns live in one place instead of in every service.
* + Instances can come and go without configuration changes.
* − Three more containers: gateway, Eureka and Redis.
* − The registry is eventually consistent: for a few seconds after start or stop, the gateway may answer `503` or
  still route to a stopped instance.
* − If Redis is unavailable, the limiter lets requests through (fail open), and the API stays up without rate
  limiting.
* − If Eureka is unavailable, the gateway keeps routing with its cached registry, but new instances are not seen.
* − Netty keeps its buffers in direct memory. The buildpack's 10 MB default broke responses under load, so the
  gateway image sets `-XX:MaxDirectMemorySize=64M`.
* − All three new containers are single instances in Compose. Production would need several gateway and Eureka
  instances (peers), and Redis with replication.
