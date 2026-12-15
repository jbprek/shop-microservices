# ADR-0008: Share event contracts as a small Java library; aggregates record contract events

**Status:** Accepted. The wire format (JSON with a type header) is replaced by Avro with Schema Registry in
[ADR-0017](0017-avro-schema-registry.md); the contract records described here stay.

## Context

Producers and consumers must agree on event shapes. Options: a schema registry with Avro/Protobuf, JSON Schema files,
per-service copies of the classes, or a shared library.

## Decision

* `platform/shop-event-contracts`: plain Java records (JSON-friendly types only), the `IntegrationEvent` interface
  and topic names. Depends only on `jmolecules-events`.
* JSON on the wire with Spring Kafka's type header (fully qualified class name); consumers trust only the contract
  packages. *(Superseded by [ADR-0017](0017-avro-schema-registry.md): Avro + Schema Registry.)*
* `platform/shop-shared-kernel`: `Money` and base exceptions. Never appears in events.
* **Aggregates record the contract events directly** instead of internal domain events that an adapter would map.
  The events are deliberately designed as the domain's published facts, and a mapping layer would duplicate every
  type. If internal and external needs diverge, introduce internal events plus a mapping step via
  `EventExternalizationConfiguration.mapping(...)`.

## Consequences

* + Compile-time safety for producers and consumers; refactoring support; one place to read all contracts.
* + `ContractSerializationTests` guards the wire format.
* − Couples services to a library version. Mitigated by additive-only evolution and the tolerant-reader rule
  (see messaging.md). Moving event classes between packages is a breaking change (type header).
* − Not language-neutral. If non-JVM consumers appear, move to a schema registry (Avro/Protobuf) or JSON Schema and
  stop sending type headers.
