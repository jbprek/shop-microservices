# Developer guide

## Rules cheat sheet

1. A service owns its **database** and its **topic**. Never read another service's data – consume its events.
2. Talk to other services **only through events** in `shop-event-contracts`.
3. The **core** (domain, application) never imports Kafka, JPA, Spring Web or Swagger. Application services publish
   with `ApplicationEventPublisher`; adapters do the rest.
4. **Every consumer is idempotent**: call `inbox.firstDelivery(event)` inside the listener's transaction.
5. **Tolerant reader**: every `@KafkaListener` class has a `@KafkaHandler(isDefault = true)` method.
6. **Evolve contracts additively** (see [messaging.md](messaging.md#contract-evolution-rules)).
7. Primary ports and web/messaging adapters use **DTOs only**.
8. Reference other aggregates **by id**.

## Recipes

### Publish a new event from a service

1. Add a record to `platform/shop-event-contracts` in the owning service's package, implementing
   `IntegrationEvent` (with `eventId`, `occurredAt`, a static `of(...)` factory and `partitionKey()` returning the
   aggregate id). Add it to `ContractSerializationTests.events()`.
2. Give it a wire format in `platform/shop-event-avro`: an `.avsc` in `src/main/avro/<context>/` (namespace
   `com.example.platform.events.avro.<context>`), a case in both directions of `AvroEventMapper`, and the event in
   `AvroRoundTripTests.events()`. `kafka-init.sh` registers every `.avsc` it finds; no change there.
3. Record it in the aggregate method that causes it (`domainEvents.add(...)`).
4. Nothing else: the application service already publishes pulled events; the service's
   `KafkaEventPublicationConfiguration` routes every `IntegrationEvent` to its topic.
5. Assert it in the service's integration test with `TopicProbe.awaitEvent(NewEvent.class, id)`.

### React to another service's event

1. Add a `@KafkaHandler @Transactional public void on(TheEvent event)` method to the listener class for that topic
   in `adapter/in/messaging` (or create a new listener class with its own `id` and the service's `groupId`).
2. Guard it: `if (inbox.firstDelivery(event)) { … }`.
3. Translate the event into a **primary port** call. Add the port method and implement it in an application
   service. No business logic in the listener.
4. If it is a new topic for this service, add its dead-letter topic (`<topic>.<service>-dlt`) to `DLT_TOPICS` in
   `docker/kafka/kafka-init.sh` and to the service's `@EmbeddedKafka(topics = …)` in the integration tests.
   Signal failures a retry cannot fix with a `DomainException` or `ResourceNotFoundException`: they skip the backoff
   and go straight to the dead-letter topic ([ADR-0016](adr/0016-resilience.md)).
5. Test it by publishing the event with `KafkaTemplate` in the integration test and awaiting the effect.

### Add a REST endpoint

Same as before the split – controller in `adapter/in/web`, `@Operation`/`@ApiErrorResponses.*` annotations, request
records with `@Schema`, response = `port.in` view record. See ADR-0010.
If the endpoint changes an existing aggregate, copy the `@Retryable(includes = OptimisticLockingFailureException.class,
…)` annotation from the other update endpoints. A concurrent update is then retried in a new transaction, and the
client gets `409` only if every attempt conflicts. An expensive read can get a `@ConcurrencyLimit` on its application
service method (rejected calls answer `503`). See [ADR-0016](adr/0016-resilience.md).
An endpoint under a path prefix the service does not own yet (e.g. a new `/api/returns`) needs a route in
`infrastructure/api-gateway/src/main/java/com/example/shop/gateway/GatewayRoutes.java`, and a case in `ApiGatewayTests`
([ADR-0020](adr/0020-gateway-and-discovery.md)).

**Who may call it** ([ADR-0023](adr/0023-authentication-and-authorization.md)): add a rule to the service's
`adapter/in/web/SecurityConfiguration`. Without a rule the endpoint is denied to everyone. Use the lowest role that
may call it, e.g. `.requestMatchers(POST, "/api/returns").hasRole(Roles.CLERK)`; roles above it pass too. A check
that depends on the data, like "only their own orders", belongs in the controller: compare with
`authentication.getName()` (the token's subject) and use `ShopSecurity.hasRole` for the hierarchy. Mark the operation
with `@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)` for Swagger UI. In tests, call it with
`.with(Tokens.clerk())` (or `customer(...)`, `manager()`, `superuser()`), and add its cases to the service's
`*SecurityTests`. If the gateway should let anonymous callers through, add the path to the gateway's
`SecurityConfiguration` as well.

### Add a field to an aggregate

1. Add it to the aggregate and its public reconstitution constructor. Lombok's class-level `@Getter` generates
   `getX()`.
2. Add it to the JPA entity (`@Getter`/`@Setter` cover it) and add a Flyway migration (see below).
3. Add it to the `port.in` view record if the API should show it.
4. Build. MapStruct maps fields with matching names on its own; for anything else the build fails with
   `Unmapped target property`, and the fix is a `@Mapping` on the `*EntityMapper` or `*ViewMapper`. See ADR-0011.

### Change a service's database schema

Each service's schema is owned by Flyway: `src/main/resources/db/migration` in the service. Hibernate runs with
`ddl-auto: validate`, so it only checks that the entities match the schema and fails at startup if they do not.

1. Change the JPA entity.
2. Add the next migration, e.g. `V2__add_product_weight.sql`. Never edit a migration that has already run. (Before
   the first release, the catalog's category and product-detail changes were folded into `V1__baseline.sql`; from now
   on, add a new version instead.)
3. Write it for PostgreSQL. The tests run the same migrations on H2 in PostgreSQL mode, so stick to portable SQL.
4. `event_publication` (Spring Modulith's outbox) is part of each service's schema too. Check its columns when you
   upgrade Spring Modulith.

### Import data or add an import

* Initial load and batch updates: `./scripts/import-data.sh <dir>` (see README, [ADR-0019](adr/0019-csv-data-import.md)).
  Change the seed data in `docker/import/`; it is applied only to a new stack (`down -v`).
* A new import (e.g. for another aggregate):
  1. Row DTO in `port/in/dto` with the values as strings (the use case parses them, so a bad value fails its row,
     not the file), a method on the service's `…Import` port.
  2. Implement it in the import service by calling the existing use cases per row; the import service stays
     non-transactional. Upsert, so a re-run changes nothing; report `applied` / `unchanged` / errors.
  3. Endpoint in `ImportController` using `CsvTable.read(csv, requiredColumns)`.
  4. If it depends on another service's data arriving by event, report such rows as pending and add a step to
     `scripts/import-data.sh` that repeats while rows are pending.

### Add a new service

1. Copy a service directory, rename package (`com.example.shop.<name>`), artifactId and port. Keep the profile files
   (`application-{dev,deployed,preprod,prod}.yml`) and the settings contract
   ([configuration.md](configuration.md)); set `DB_USERNAME` / `DB_PASSWORD` in `application-dev.yml` to the new
   role.
2. Add it to the root `pom.xml` `<modules>`, `docker/docker-compose.yml` (service with
   `image: shop/<name>-service:${SHOP_IMAGE_TAG:-latest}`, its own `DB_USERNAME` / `DB_PASSWORD`, a secret in
   `docker/docker-compose.secrets.yml`, and
   `depends_on: kafka-init: { condition: service_completed_successfully }`), and `Topics`. Add its topic to `TOPICS`
   and the dead-letter topics of what it consumes to `DLT_TOPICS` in `docker/kafka/kafka-init.sh`.
   Keep the Avro settings of the Kafka section in `application.yml` and the `shop-event-avro` runtime dependency
   ([ADR-0017](adr/0017-avro-schema-registry.md)).
   Add its role and schema to `docker/postgres/init.sql` (role, schema and password = the service name;
   [ADR-0018](adr/0018-shared-postgres-schema-per-service.md)), then recreate the volume with `down -v`.
3. Keep `<spring-boot.build-image.skip>false</spring-boot.build-image.skip>` in its pom, so it gets an image.
4. Keep `ArchitectureTests` and `TopicProbe` as they are – they work for any service.
5. Keep the `eureka` section of `application.yml` and the `spring-cloud-starter-netflix-eureka-client` dependency, and
   set `EUREKA_URL` in Compose (via `x-service-env`) plus `depends_on: discovery-server`. In the gateway, add routes
   for its API paths and its `/<name>-service/v3/api-docs` (`GatewayRoutes`), and add it to
   `springdoc.swagger-ui.urls` ([ADR-0020](adr/0020-gateway-and-discovery.md)). Keep `spring.threads.virtual` and
   `spring.task.execution.simple.concurrency-limit` in `application.yml` ([ADR-0021](adr/0021-virtual-threads.md)).
   Keep the `shop-security` dependency, the `spring.security.oauth2.resourceserver` section with `OAUTH2_*` in
   `shop.required-settings`, a `SecurityConfiguration`, the test `Tokens` and the `OAUTH2_*` lines of
   `application-test.yml` ([ADR-0023](adr/0023-authentication-and-authorization.md)).
6. Keep `@EnableResilientMethods` and `@EnableScheduling` on the application class, `OutboxResubmission` in
   `adapter/out/messaging`, the `409`/`503` handlers in `ApiExceptionHandler`, and the timeout and staleness settings
   in `application.yml` ([ADR-0016](adr/0016-resilience.md)).

### Build container images

Images are built by Spring Boot with Cloud Native Buildpacks (`spring-boot:build-image`), not by a Dockerfile
([ADR-0014](adr/0014-spring-boot-buildpack-images.md)). Docker must be running; the first build pulls the Paketo
builder.

```bash
mvn -DskipTests spring-boot:build-image                                       # all services, Eureka and the gateway
mvn -pl services/orders-service -am -DskipTests spring-boot:build-image      # one service
```

* Each service (and `discovery-server`, `api-gateway`) becomes `shop/<service>:<project version>` and
  `shop/<service>:latest`. The image config (name, tags,
  `BP_JVM_VERSION` = `java.version`) is in the root `pom.xml`. The parent and the platform libraries are skipped
  (`spring-boot.build-image.skip`).
* `docker/docker-compose.yml` runs `latest`; set `SHOP_IMAGE_TAG` to run another tag.
* Compose does not build the service images: after a code change, rebuild the image, then
  `docker compose -f docker/docker-compose.yml up -d <service>` to recreate the container.
* The web apps are the exception ([ADR-0024](adr/0024-web-frontends.md)): each has a Dockerfile (Node build, nginx),
  and Compose builds it: `docker compose -f docker/docker-compose.yml up -d --build shop-web`. See
  [frontend/README.md](../frontend/README.md). The React versions in `frontend-react/` work the same way, under the
  Compose profile `react` ([ADR-0025](adr/0025-react-frontends.md)).

## Testing strategy

| Level | Where | What |
|---|---|---|
| Domain unit tests | `*/domain/*Test` | invariants, state machines, allocation – no Spring, milliseconds |
| Contract tests | `ContractSerializationTests`, `AvroRoundTripTests` | every event round-trips through JSON (outbox) and through Avro + registry (wire); `.avsc` files equal the generated schemas |
| Architecture | `ArchitectureTests` (each service) | hexagonal, DDD, framework-free domain, Kafka/OpenAPI confinement |
| Gateway | `ApiGatewayTests`, `UnavailableServiceTests`, `RedisClientRateLimiterTests` | routes, API docs, correlation id, CORS, `429`, fail-open, `503` for missing or unreachable instances – against stub services found through Spring Cloud's simple discovery client, with a mocked rate limiter (no Eureka, no Redis) |
| Security | `ShopSecurityTests`, `ShopSecurityWebTests` (shop-security), `*SecurityTests` (each service) | role mapping and hierarchy, 401/403 problem details, deny by default; each service's access table, and orders' "own orders only" |
| Service integration | `*ServiceIntegrationTests`, `*ImportIntegrationTests` | `@SpringBootTest` + `@EmbeddedKafka` + H2: REST in, events out; other services simulated by publishing their events |
| Web apps | `*.spec.ts` in `frontend/*` (Vitest, `npm test -- --watch=false`); `*.test.js[x]` in `frontend-react/*` (Vitest + Testing Library, `npm test -- --run`) | role hierarchy and guard, token claims, API calls, error snackbar, cart, forms; the React tests also drive whole pages against a fake API |
| System | `scripts/smoke-test.sh` | the real thing: buildpack images run with `docker/docker-compose.yml` |

Each service is tested **alone** – the other services are represented only by their events. That is what makes them
independently deployable.

**Coverage.** `mvn verify` enforces JaCoCo minimums per module (`jacoco.line.minimum` / `jacoco.branch.minimum` in the
parent `pom.xml`). Data carriers are not counted: put new JPA entities in an `entity` subpackage of their adapter and
new use-case DTOs (views, commands) in `port/in/dto` or `port/out/dto`; integration events in `shop-event-contracts`
are excluded as a whole. Keep logic out of these packages – it would go untested without failing the build.

## Troubleshooting

| Symptom | Likely cause | Check |
|---|---|---|
| `Required settings missing for profile(s) [prod, deployed]: …` at startup | a deployed profile without those env vars or secret files | [configuration.md](configuration.md); secret files must be named exactly like the setting |
| `401` with a token that looks fine | the token's `iss` differs from `OAUTH2_ISSUER_URI` (e.g. requested through another host name than `KC_HOSTNAME`), it expired (15 min in the dev realm), or the keys at `OAUTH2_JWK_SET_URI` are unreachable | the service's log at DEBUG for `org.springframework.security`; decode the token's `iss`/`exp` |
| `403` | the token's role is too low, or the path has no rule in `SecurityConfiguration` (denied by default) | the table in [ADR-0023](adr/0023-authentication-and-authorization.md); `realm_access.roles` in the token |
| A customer who signed up gets `403` | the account lacks the `user` role: created before registration was set up, or Keycloak still has an older realm import | the token's `realm_access.roles`; `docker compose … up -d --force-recreate keycloak` re-imports the realm (and drops signed-up users) |
| A web app loops back to Keycloak, or Keycloak says `Invalid parameter: redirect_uri` | the app runs on another port or host than its client allows, or Keycloak still has an older realm import | the client's redirect URIs and web origins in `docker/keycloak/shop-realm.json`; re-import as above |
| A web app's calls fail with a CORS error in the browser console (snackbar: "The shop is not reachable") | its origin is not in `GATEWAY_CORS_ALLOWED_ORIGINS`, or the gateway is down | the gateway's setting ([configuration.md](configuration.md)); `curl http://localhost:9090/actuator/health` |
| `shop.localhost:9090` (or `clerk.`, `manager.`) does not open, or answers `503` | the client does not resolve `*.localhost`, the React containers are not running (`--profile react`), or `GATEWAY_FRONTENDS` lacks the host; right after an app's container restarts, give it a little while | `curl --resolve shop.localhost:9090:127.0.0.1 http://shop.localhost:9090/`; the gateway log names the unavailable web app |
| `404` for an order that exists | it belongs to another customer (customers see only their own orders) | sign in as its customer or as a manager |
| Order stays `PLACED` | inventory-service down, or the `OrderPlaced` never left orders | inventory logs; `event_publication` rows with `completion_date IS NULL` in the `orders` schema |
| `Unknown product` when ordering a new product | product replica not yet updated (eventual consistency) or orders not consuming | retry after a moment; consumer group lag of `orders-service` in kowl (http://localhost:8090) |
| Records in `…-dlt` | listener failed after its retries, or failed permanently | DLT headers carry the exception; fix and replay |
| `Error retrieving Avro schema` / `Subject … not found` when sending | the event's schema is not registered (services do not auto-register) | `docker compose … logs kafka-init`; add the `.avsc`, rerun `docker compose … up kafka-init` |
| `kafka-init` exits with HTTP 409 | the changed `.avsc` is not BACKWARD compatible with the registered version | add fields with defaults only, or introduce a new event type |
| `No Avro schema for …` | a new event record without a case in `AvroEventMapper` | add the `.avsc` and the mapper case |
| `IllegalTransactionStateException` from `IdempotentConsumer` | listener method missing `@Transactional` | annotate the `@KafkaHandler` method |
| Services do not start | they wait for `kafka-init` to finish successfully | `docker compose … ps -a`, `logs kafka-init` |
| Gateway answers `503` right after start | the service is not registered yet, still DOWN while starting, or not in the gateway's copy of the registry | wait ~15 s; http://localhost:8761 shows the instances and their status |
| Gateway answers `429` | the client exceeded 20 requests/s (burst 40) | back off; tune `shop.rate-limit.*` in the gateway |
| Gateway logs `Rate limiting unavailable` | Redis down: requests pass unlimited | `docker compose … ps redis`; limiting resumes by itself |
| `Hikari … Connection is not available` under load | more concurrent work than 10 connections: with virtual threads only explicit limits bound concurrency | check `spring.task.execution.simple.concurrency-limit` and the bulkhead ([ADR-0021](adr/0021-virtual-threads.md)) |
| Service logs `Cannot execute request on any known server` | discovery-server not running (e.g. service started from the IDE) | start `discovery-server`, or set `EUREKA_ENABLED=false` |
| No sample data after `up` | `data-import` skipped (catalog not empty) or failed | `docker compose … logs data-import`; run `./scripts/import-data.sh docker/import` |
| Stock rows stay `pending` | inventory has not received the products' `ProductRegistered` (inventory down, consumer lag) | consumer group `inventory-service` in kowl; rerun the import |
| Batch update reverted | an old file imported later wins: imports set absolute values | import only the files with the change |
