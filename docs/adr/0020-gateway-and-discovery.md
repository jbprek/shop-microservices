# ADR-0020: API gateway (Spring Cloud Gateway) with Eureka discovery

**Status:** Accepted. Completes the rate-limiting part of ADR-0016. Revised: the gateway moved from WebFlux to
WebMVC on virtual threads (see "Why WebMVC" and ADR-0021).

## Context

Clients addressed each service directly (8081-8083) and needed to know which service owns which path. Edge concerns
had no home: per-client rate limiting (deferred in ADR-0016), CORS for browser clients, a correlation id to follow a
request through the logs, and one place for the API documentation. Each service had its own Swagger UI.

The services never call each other over HTTP; they collaborate through Kafka. A registry is therefore needed only
for the way in, from the gateway to the services.

## Decision

* **`infrastructure/api-gateway`**: Spring Cloud Gateway **Server WebMVC** on virtual threads (Spring Cloud 2025.1,
  which supports Boot 4.1), on port 9090 (8080 until ADR-0026). Routes are Java (`GatewayRoutes`), by API path, so clients see one API:
  * `/api/products/**`, `/api/categories/**`, `/api/imports/{categories,products}` → `lb://catalog-service`
  * `/api/orders/**` → `lb://orders-service`
  * `/api/inventory/**`, `/api/imports/stock` → `lb://inventory-service`
  * `/<service>/v3/api-docs` → that service's OpenAPI document, for **one Swagger UI** at `/swagger-ui.html` with a
    dropdown per service. The services publish the relative server `/`, so "Try it out" works through the gateway and
    directly.
* **Rate limiting:** `RateLimitFilter` on every route, keyed by client IP (`X-Forwarded-For` is not trusted).
  Bucket4j keeps the token buckets in Redis (`RedisClientRateLimiter`), so the limit holds across gateway instances.
  Defaults are 20 requests/s with a burst of 40 (`shop.rate-limit.*`). Every response carries
  `X-RateLimit-Remaining`; over the limit, the gateway answers `429` without calling the service.
* **Unavailable services:** no registered instance, or an instance that does not answer, gives `503` with
  `Retry-After` and a problem detail. Responses of reachable services, errors included, pass through unchanged.
* **Correlation id:** `CorrelationIdFilter` keeps a well-formed `X-Request-Id` from the client or generates one,
  passes it to the service, returns it, and logs each request with it.
* **CORS** is configured once in the gateway (`GATEWAY_CORS_ALLOWED_ORIGINS`).
* **Authentication** (added by [ADR-0023](0023-authentication-and-authorization.md)): the gateway rejects calls
  without a valid token, except browsing the catalog and the API docs, and forwards the token to the services, which
  check the roles.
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

### Why WebMVC

The gateway started on WebFlux, the original and most complete variant. It moved to WebMVC so that every component
uses one programming model: blocking servlet code on virtual threads (ADR-0021). Virtual threads give a blocking
proxy the concurrency that was the reason for the reactive stack, and filters and tests become plain code.

What WebMVC lacks and how it is covered:

* No `default-filters` and no `globalcors` in configuration: the routes are written in Java, and one helper applies
  the same filters to every route (error mapping → rate limiting → load balancing). CORS and the correlation id are
  servlet filters in front of everything.
* Its `Bucket4jFilterFunctions.rateLimit` fails the request when Redis is down. `RateLimitFilter` uses Bucket4j
  directly and fails open instead.
* A route whose service has no instance would answer `500`; the error-mapping filter turns that into `503`.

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
* − A little more own code than with WebFlux (routes, rate limit filter, error mapping), all covered by
  `ApiGatewayTests` and `UnavailableServiceTests`.
* − All three new containers are single instances in Compose. Production would need several gateway and Eureka
  instances (peers), and Redis with replication.
