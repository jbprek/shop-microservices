# ADR-0017: Avro with Schema Registry on the wire; topics and schemas created by an init container

**Status:** Accepted. Replaces the wire-format part of [ADR-0008](0008-shared-contracts-library.md) (JSON with a
type header). The contract records of ADR-0008 stay.

## Context

Events went over Kafka as JSON, with Spring Kafka's `__TypeId__` header naming the Java class. Only JVM consumers
that have the contracts library could read them reliably, and nothing checked that a changed event was still
compatible with its consumers. Each service created its own topics and dead-letter topics with `NewTopic` beans.

## Decision

* **Avro on the wire, Confluent Schema Registry as the contract registry.** One `.avsc` per event type in
  `platform/shop-event-avro/src/main/avro`; `avro-maven-plugin` generates classes from them.
* **Avro stays at the Kafka edge.** The Java records in `shop-event-contracts` remain what the domain records, what
  the outbox stores (as JSON, in `event_publication`) and what listeners receive. `IntegrationEventAvroSerializer`
  and `IntegrationEventAvroDeserializer` (shop-event-avro) convert records ↔ generated classes (`AvroEventMapper`)
  and delegate to Confluent's `KafkaAvroSerializer` / `KafkaAvroDeserializer`. The services only name these classes
  in `application.yml` and depend on shop-event-avro with `runtime` scope, so the domain, the application layer and
  the listeners stay as they were. Generated Avro classes in the domain would also have broken the outbox's JSON
  serialization.
* **One subject per event type** (`RecordNameStrategy`; subject = the record's full name). A topic carries several
  event types, which the default one-schema-per-topic subject (`<topic>-value`) cannot express without union schemas.
  Dead-letter topics need no subjects of their own.
* **The init container owns topics and schemas.** `docker/kafka/kafka-init.sh` (modelled after the team's existing
  init script) waits for the broker, creates all topics and dead-letter topics, waits for Schema Registry and
  registers every `.avsc` with retries. The services start only after it succeeded
  (`service_completed_successfully`) and run with `auto.register.schemas: false`: they neither create topics nor
  register schemas. A schema change is a reviewed change of an `.avsc` file, checked by the registry (BACKWARD
  compatibility, its default) when it is registered.
* **Confluent Platform 8.3.1 images** (`cp-kafka` in single-node KRaft mode, `cp-schema-registry`) replace
  `apache/kafka`, matching the 8.3.1 serializers. **kowl** (Redpanda Console) replaces Kafka UI for administration;
  it decodes Avro through the registry.
* Tests use Confluent's in-memory registry (`schema.registry.url: mock://shop-<service>`, auto-registration on) and
  create the topics with `@EmbeddedKafka(topics = …)`.

## Consequences

* + Language-neutral, compact, schema-checked contracts; any Avro client (and kowl) can read every topic.
* + Incompatible changes are rejected by the registry when `kafka-init.sh` registers them, before any service
  publishes.
* + No change to domain, outbox or listener code.
* − Two representations of each event (record and `.avsc`) plus a mapper: a new event or field touches three places.
  `AvroRoundTripTests` checks every event round-trips and that the `.avsc` files equal the generated schemas.
* − Amounts have a fixed scale of 4 on the wire; values with more decimals are rejected rather than rounded.
  Timestamps have microsecond precision.
* − Topic and dead-letter topic names are defined in two places (`Topics` / `KafkaConsumerConfiguration` and
  `kafka-init.sh`). A consumed topic without its dead-letter topic in the script makes dead-lettering fail.
* − Running a service outside Compose needs Kafka, the topics and the registered schemas (e.g. the Compose stack
  without the service). Schema Registry is another component to run and secure.
* − Confluent artifacts come from `https://packages.confluent.io/maven/` (declared in the root `pom.xml`).
