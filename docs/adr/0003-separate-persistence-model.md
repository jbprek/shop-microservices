# ADR-0003: Separate persistence model, mapped in the secondary adapter

**Status:** Accepted (carried over from the monolith)

## Context

Aggregates must enforce invariants through constructors and methods, use immutable value objects and strongly typed
identifiers. JPA wants no-arg constructors, mutable fields and mapping annotations.

Options:

1. **Annotate the domain with JPA** – simplest, but couples the domain to the persistence technology and weakens
   encapsulation.
2. **jMolecules ByteBuddy plugin** (`jmolecules-bytebuddy` + `jmolecules-jpa`/`jmolecules-spring`) – keeps JPA
   annotations out of the source; the build plugin generates JPA mappings for types implementing `AggregateRoot`,
   `Entity`, `Identifier`, and converters for value objects. Elegant, but requires a build plugin and some knowledge of
   what is generated.
3. **Separate JPA entities in `adapter.out.persistence`**, mapped by hand.

## Decision

Option 3. The domain is plain Java; the adapter maps between `Order` and `OrderEntity` etc. Aggregates offer a
`restore(...)` factory for reconstitution (which does not record events) besides the intention-revealing creation
factory (`place`, `register`, `track`).

`save` loads the managed entity if present and copies state onto it, so `@Version` optimistic locking keeps working.

## Consequences

* + Domain fully independent of JPA; the persistence schema can evolve separately.
* + Easy to read for people new to jMolecules.
* − Mapping code per aggregate.
* Option 2 remains a good choice for teams that want less mapping code – the domain types already implement the
  jMolecules interfaces the plugin needs.
