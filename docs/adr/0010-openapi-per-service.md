# ADR-0010: OpenAPI documentation per service, code-first, confined to the web adapter

**Status:** Accepted (monolith ADR-0007, adapted)

## Decision

* Each service uses springdoc-openapi 3.x and serves its own spec (`/v3/api-docs`) and Swagger UI
  (`/swagger-ui.html`). No module groups any more – one service, one API.
* `OpenApiConfiguration`, `ApiErrorResponses` (reusable 400/404/422 `ProblemDetail` responses) and
  `ApiExceptionHandler` live in each service's `adapter.in.web` package – copied, not shared (ADR-0002).
* Controllers carry `@Tag`, `@Operation`, `@Parameter`; request records `@Schema`. Port DTOs stay un-annotated.
* Operation descriptions mention asynchronous effects (e.g. order confirmation) so API consumers understand eventual
  consistency.
* `ArchitectureTests.openApiIsConfinedToWebAdapters` enforces the placement.

## Consequences

* + Each team owns and versions its API independently.
* − No single entry point / aggregated UI. An API gateway (Spring Cloud Gateway) with springdoc's aggregated
  `urls` configuration would provide one if needed.
