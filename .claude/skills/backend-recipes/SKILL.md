---
name: backend-recipes
description: Add or change backend behaviour in shop-microservices — a new event, a consumer, a REST endpoint, an aggregate field, a database schema change, a data import, or a new service. Gives the recipe to follow and the checklist of what is easy to miss.
---

# Backend changes

The recipes are in [docs/developer-guide.md](../../../docs/developer-guide.md). **Read the matching section first and
follow it.** This skill adds what is easy to miss.

| Task | Developer guide section |
|---|---|
| Publish a new event | "Publish a new event from a service" |
| Consume another service's event | "React to another service's event" |
| REST endpoint | "Add a REST endpoint" |
| Aggregate field | "Add a field to an aggregate" |
| Schema change | "Change a service's database schema" |
| Data import | "Import data or add an import" |
| New service | "Add a new service" |

## Checklists

**New event**
- [ ] Record in `platform/shop-event-contracts`, added to `ContractSerializationTests.events()`.
- [ ] `.avsc` in `platform/shop-event-avro/src/main/avro/<context>/`, both directions in `AvroEventMapper`, and the
  event in `AvroRoundTripTests.events()`.
- [ ] Recorded by the aggregate (`domainEvents.add`); the integration test asserts it with `TopicProbe.awaitEvent`.
- [ ] `docs/messaging.md` event catalogue.

**New consumer**
- [ ] `@KafkaHandler @Transactional`, guarded by `inbox.firstDelivery(event)`, calling a primary port with no logic
  in the listener.
- [ ] The listener class keeps its `@KafkaHandler(isDefault = true)`.
- [ ] For a new topic: the DLT in `DLT_TOPICS` (`docker/kafka/kafka-init.sh`) and in `@EmbeddedKafka(topics = …)`.
- [ ] Permanent failures throw `DomainException` / `ResourceNotFoundException`, so they go straight to the DLT.

**New endpoint**
- [ ] Controller in `adapter/in/web`, with request records annotated `@Schema` and a view record as response.
- [ ] OpenAPI: `@Operation`, `@ApiErrorResponses.*`, and `@SecurityRequirement` when it needs a token.
- [ ] A rule in the service's `SecurityConfiguration` (denied by default) and cases in `*SecurityTests`, with
  `.with(Tokens.clerk())` and the like.
- [ ] Updates of an aggregate get the `@Retryable(includes = OptimisticLockingFailureException.class, …)` copied from
  the other update endpoints.
- [ ] A new path prefix: a route in the gateway's `GatewayRoutes` and a case in `ApiGatewayTests`. If the path is
  public, also a rule in the gateway's `SecurityConfiguration`.

**Schema change**
- [ ] A new `V<n>__*.sql` in the service's `src/main/resources/db/migration`; never edit one that has run.
- [ ] Portable SQL: the tests run it on H2 in PostgreSQL mode.

**New setting**
- [ ] `${ENV_VAR}` in `application.yml`, the local default in `application-dev.yml`, and a line in
  `shop.required-settings` if it is required.
- [ ] Compose environment, `docker/docker-compose.secrets.yml` if it is secret, and `docs/configuration.md`.

## Build and verify

```bash
mvn -B -q -pl services/<service> -am verify    # tests, ArchitectureTests, Jacoco check
mvn -B -q verify                               # when platform/ changed: every module depends on it
```

- `ArchitectureTests` must stay green; fix the code, not the test.
- When runtime behaviour changes, rebuild the image and run the `verify-stack` skill.
- Record new decisions with the `new-adr` skill.
