# ADR-0002: Hexagonal architecture inside each service, expressed with jMolecules

**Status:** Accepted (carried over from the monolith, extended for messaging)

## Decision

Every service has the same package layout, each package carrying one jMolecules stereotype in `package-info.java`:

| Package | Stereotype |
|---|---|
| `domain`, `application` | `@Application` |
| `port.in` / `port.out` | `@PrimaryPort` / `@SecondaryPort` |
| `adapter.in.web`, `adapter.in.messaging` | `@PrimaryAdapter` |
| `adapter.out.persistence`, `adapter.out.messaging` | `@SecondaryAdapter` |

Kafka is "just another adapter": incoming events enter through `adapter.in.messaging` and call primary ports like
REST does; outgoing events leave through Spring's event publisher and are routed by `adapter.out.messaging`.

## Consequences

* + The split from the monolith moved hexagons almost unchanged – the boundaries were already there.
* + Replacing Kafka (e.g. with RabbitMQ) touches only the two messaging adapters and configuration.
* − Some duplication across services (error handler, inbox, test helpers). Accepted: services must not share
  infrastructure code that would force lock-step upgrades.
