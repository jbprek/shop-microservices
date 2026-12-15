# ADR-0022: Environments and externalized configuration

**Status:** Accepted.

## Context

The system is to run in three environments: dev, pre-production and production. Each application had one
`application.yml` with the dev values built in: `localhost` endpoints, and database passwords equal to the role
names. Docker Compose overrode a few of them through Spring's own names (`SPRING_DATASOURCE_URL`, …). Nothing
stopped a deployed instance from starting with a dev value it was not given, and there was no place for secrets.
Where preprod and prod will run (Compose on servers, Kubernetes, …) is not decided yet.

## Decision

* **One image for every environment.** It differs only by the Spring profile, env vars and secret files.
* **Profiles in three layers**, in every application:
  * `application.yml`: what is the same everywhere. Endpoints and credentials are placeholders without a default
    (`${DB_URL}`); tunables have one (`${DB_POOL_SIZE:10}`).
  * `application-dev.yml`: the local defaults for those settings (`DB_URL: jdbc:postgresql://localhost:5433/shop`,
    …), plus health details. `spring.profiles.default: dev`, so the IDE, `mvn spring-boot:run` and the tests'
    defaults need no setup.
  * `preprod` and `prod` are both in the profile group `deployed`. `application-deployed.yml` holds what they share:
    JSON logs (ECS) and less chatty Eureka timings. `application-preprod.yml` / `application-prod.yml` hold only
    their differences: prod serves no API docs or Swagger UI; preprod shows health details.
* **One settings contract with short, shared names.** The same `DB_URL`, `KAFKA_BOOTSTRAP_SERVERS`,
  `SCHEMA_REGISTRY_URL`, `EUREKA_URL`, … are used in every service, instead of Spring's property names. They are
  listed in [configuration.md](../configuration.md), with templates in `config/environments/*.env.example`.
  * Kafka and Schema Registry security (SASL, registry basic auth) are settings that default to off, so a secured
    cluster needs configuration, not code.
* **Fail fast.** Each application lists the settings it cannot run without in `shop.required-settings`.
  `platform/shop-config-check` (an `EnvironmentPostProcessor`) stops startup before anything is created, naming
  every missing one. Spring alone would bind the unresolved `${DB_URL}` as a literal value and fail later with a
  misleading error, or not at all.
* **Secrets as files.** `spring.config.import: optional:configtree:/run/secrets/` turns the file
  `/run/secrets/DB_PASSWORD` into the setting `DB_PASSWORD`, so one placeholder is filled from a file when deployed
  and from the dev default locally. This works with Docker secrets and with Kubernetes Secrets mounted as a volume.
  Secrets are never in images, the repository or the container environment. `docker/docker-compose.secrets.yml`
  shows the setup.

### Why not Spring Cloud Config Server or Vault (yet)

A Config Server adds a service that every application needs before it can start, and its own availability and
security. Vault needs a server per environment. Env vars plus secret files are understood by every platform the
system may end up on. Both can be added later without changing the applications' settings contract: a Config Server
or Vault would provide the same property names.

## Consequences

* + The same build artifact moves from dev to preprod to prod; only the environment differs.
* + A missing setting stops the deployment with one clear message instead of a half-working instance.
* + Dev stays zero-config.
* − Every new required setting must be added in three places: the placeholder in `application.yml`, the dev
  default in `application-dev.yml`, and `shop.required-settings`, plus the table in `configuration.md`.
* − Changing a setting needs a restart (no runtime refresh). That is acceptable for these settings.
* − If `SPRING_PROFILES_ACTIVE` is forgotten in a deployed environment, the application runs as `dev`. It then uses
  the localhost endpoints and cannot connect, so it fails rather than reaching a real system with dev credentials.
