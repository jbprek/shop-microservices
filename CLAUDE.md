# shop-microservices

An online shop split into microservices: Spring Boot 4.1 on Java 25 and Spring Cloud. The parts:
- three services: catalog, orders, inventory;
- events through Kafka + Avro (Schema Registry), published with a Spring Modulith outbox;
- one Postgres with a schema per service;
- Keycloak for logins and roles;
- the API gateway (Spring Cloud Gateway WebMVC, port 9090) and Eureka;
- React + MUI web apps in plain JavaScript.

Everything runs with Docker Compose. Start with [README.md](README.md), [docs/architecture.md](docs/architecture.md)
and [docs/developer-guide.md](docs/developer-guide.md) (recipes, testing, troubleshooting). Decisions are in
[docs/adr/](docs/adr).

## Layout

```
platform/        shared libraries: shared kernel, event contracts, Avro mapping, config check, security
services/        catalog-, orders-, inventory-service (hexagonal: domain, application, port, adapter)
infrastructure/  discovery-server (Eureka), api-gateway (routes, CORS, rate limit, web apps by host name)
frontend/        shop-web, shop-clerk, shop-manager: one React app per role (Vite, MUI, plain JS + JSDoc)
docker/          docker-compose.yml, Keycloak realm, Kafka init, Postgres init, sample import data
scripts/         smoke-test.sh (end to end), import-data.sh (CSV import)
docs/            architecture, messaging, domain model, configuration, developer guide, adr/
```

## Commands

```bash
mvn -B -q verify                                    # all modules: tests + Jacoco coverage check
mvn -B -q -pl services/orders-service -am verify    # one module (add -o when offline)
mvn -DskipTests spring-boot:build-image             # images shop/<service>:latest (-pl … -am for one)

source ~/.nvm/nvm.sh                                # Node 26 through nvm; every shell needs it
cd frontend/shop-web && npm ci && npm run lint && npx vitest run && npm run build && npx prettier --check src vite.config.js

docker compose -f docker/docker-compose.yml ps      # always before up
docker compose -f docker/docker-compose.yml up -d --build
./scripts/smoke-test.sh
docker compose -f docker/docker-compose.yml down -v
```

The URLs:
- the gateway (API + Swagger UI) is at http://localhost:9090, and Keycloak at http://localhost:8180;
- the apps are at http://shop.localhost:9090, http://clerk.localhost:9090 and http://manager.localhost:9090, or
  directly on ports 3000–3002.

Dev users, with the password equal to the name:

| User | Role |
|---|---|
| `alice`, `bob` | user |
| `clara` | clerk |
| `mike` | manager |
| `sam` | superuser |

## Working rules

- **Never commit or push** unless asked; the user commits.
- **Docker:**
  - run `docker compose … ps` before `up`; if something is already running, ask;
  - only stop or remove the stacks and images you started;
  - finish with `down -v`.
- **Temporary files** go in the session's tmp dir (`$CLAUDE_JOB_DIR/tmp` in background sessions), never in `/tmp`,
  and never in the repo (`tmp/` is tracked). Secret files only in `config/secrets/`
  (gitignored), deleted when done.
- **Ask before architectural choices.** Record each decision as an ADR (skill `new-adr`).
- **For larger work**, plan first, then go to the end: code, tests, docs, verification.

## Architecture rules

The full list is in [docs/developer-guide.md](docs/developer-guide.md#rules-cheat-sheet).
- A service owns its schema and topic; other services learn about its data only through events in
  `shop-event-contracts`.
- The domain and application code never import Kafka, JPA, Spring Web or Swagger; adapters do that work.
- Consumers are idempotent (`inbox.firstDelivery`) and tolerant (a default `@KafkaHandler`).
- Contracts evolve additively. Ports and adapters exchange DTOs; aggregates reference each other by id.
- `ArchitectureTests` in each service enforce this; keep them green and don't weaken them.

## Conventions

- **Java:**
  - tabs for indentation;
  - Javadoc explains *why* and names the ADR (`docs/adr/0016`);
  - Lombok `@Slf4j` for logging, never a hand-written logger;
  - MapStruct for mapping between layers.
- **Tests:** test names read as sentences (`rejectsAnonymousCallsToEverythingElseAtTheEdge`).
- **Security** denies by default:
  - every endpoint needs a rule in its service's `SecurityConfiguration` and cases in `*SecurityTests`;
  - a new API path prefix also needs a gateway route (`GatewayRoutes`, `ApiGatewayTests`).
- **Schema changes:** a new Flyway migration `V<n>__*.sql`; never edit one that has run.
- **Settings:**
  - env vars, with local defaults in `application-dev.yml`;
  - a required setting goes into `shop.required-settings` and [docs/configuration.md](docs/configuration.md).
- **Web apps:**
  - plain JavaScript, with JSDoc shapes in `src/core/models.js`;
  - `src/core/` is copied into each app, and shop-manager contains the clerk screens, so change every copy (skill
    `frontend-change`).

## Definition of done

- Tests and builds pass for everything that changed (`mvn … verify`; lint, tests and build for each touched app).
- Docs are up to date:
  - an ADR for a new decision;
  - README tables, `docs/configuration.md`, and the developer guide's recipes, testing and troubleshooting rows.
- After a rename or removal, grep for stale names, ports and links.
- Changes to runtime behaviour (services, gateway, realm, Compose, web apps) are checked on Docker (skill
  `verify-stack`).
- The final report says what changed, how it was checked, and what the user must do (rebuild images, recreate the
  Keycloak volume, …).
