# ADR-0012: Lombok for accessors, jMolecules annotations instead of jMolecules types

**Status:** Accepted. Builds on [ADR-0011](0011-mapstruct-mapping.md).

## Context

MapStruct (ADR-0011) needs JavaBean getters on the aggregates and getters/setters on the JPA entities. Written by
hand, they were most of the code in those classes.

The domain marked its DDD building blocks by implementing jMolecules types (`AggregateRoot<T, ID>`,
`Entity<A, ID>`, `Identifier`, `ValueObject`, `Repository<T, ID>`, `DomainEvent`). jMolecules offers the same concepts
as annotations (`org.jmolecules.ddd.annotation`, `org.jmolecules.event.annotation`).

## Decision

* **Lombok** generates the accessors:
  * Aggregates and entities: class-level `@Getter`. The internal `domainEvents` list has `@Getter(AccessLevel.NONE)`;
    getters with logic stay hand-written (`StockItem.getReservations()` returns an unmodifiable view), and Lombok
    skips names that already exist. Constructors and factories stay hand-written, because they check invariants.
  * JPA entities: `@Getter`, `@Setter` where state changes, `@NoArgsConstructor(access = PROTECTED)` for JPA. `id`
    has no setter, `version` no accessors, `OrderEntity.lines` no setter (Hibernate must keep tracking the same
    collection), and `StockItemEntity.setReservations` stays hand-written (clear + put all).
  * JavaBean names only, no fluent accessors: MapStruct depends on them. Root `lombok.config` holds the settings.
  * In the compiler's processor path Lombok runs before MapStruct, via `lombok-mapstruct-binding` (root `pom.xml`).
  * Lombok is a compile-time dependency only (`optional`, excluded from the Spring Boot jar).
  * Loggers: `@Slf4j` (field `log`) instead of a hand-written `LoggerFactory.getLogger(...)` field.
* **jMolecules annotations** replace the jMolecules types: `@AggregateRoot` and `@Entity` with `@Identity` on the id
  field, `@ValueObject` for value objects and for the id records, `@Repository` on the secondary ports, and
  `@DomainEvent` on each event record. `IntegrationEvent` stays the project's own interface (event id, time,
  partition key) and no longer extends jMolecules' `DomainEvent`.

## Consequences

* + Much less boilerplate. A new field needs no hand-written getter or setter.
* + The domain depends on jMolecules only through annotations, not through its type hierarchy.
* + `JMoleculesDddRules` in `ArchitectureTests` now checks that every aggregate and entity declares an `@Identity`.
* − The rule that an entity is only used inside its own aggregate (`entitiesShouldBeDeclaredForUseInSameAggregate`)
  only works with the `Entity<Aggregate, ID>` type, which names the aggregate. With annotations, nothing checks that
  `OrderLine` stays inside `Order`.
* − Ids are no longer typed as identifiers. The annotation model has no identifier marker, so they are value objects.
* − Lombok is needed at compile time, including in the domain. Its annotations are source-only, so the compiled
  domain does not depend on it and `ArchitectureTests.domainIsFreeOfFrameworks` still passes. IDEs need the Lombok
  plugin or annotation processing enabled.
