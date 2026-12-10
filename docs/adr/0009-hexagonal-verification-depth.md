# ADR-0009: Verify the hexagonal architecture at SEMI_STRICT depth

**Status:** Accepted

## Context

jMolecules' ArchUnit rules (`JMoleculesArchitectureRules.ensureHexagonal(VerificationDepth)`) offer three depths:

| Depth | Adapters/ports may access non-port application code (domain)? |
|---|---|
| `STRICT` (default of `ensureHexagonal()`) | No – neither primary nor secondary side |
| `SEMI_STRICT` | Secondary side yes, primary side no |
| `LENIENT` (what Spring Modulith's `verify()` applies) | Both sides yes |

Under `STRICT`, a repository port could not even be typed to its aggregate (`Orders.save(Order)`), forcing DTOs on the
driven side too.

## Decision

`ArchitectureTests` uses **`SEMI_STRICT`**:

* **Primary side** (controllers, listeners, `port.in`) – only use-case interfaces and DTOs. The model can be refactored
  without touching the API layer, and adapters cannot bypass use cases by calling domain methods.
* **Secondary side** (`port.out`, persistence/ACL adapters) – may use domain types; repositories are about aggregates.

Applied per service in `ArchitectureTests`, together with rules that keep Kafka in messaging adapters and frameworks out of the domain.

## Consequences

* + Strong protection where most accidental coupling happens (controllers grabbing entities).
* + No artificial DTO layer between application and repositories.
* − Application services must map aggregates to view records.
