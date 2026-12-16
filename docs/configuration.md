# Configuration and environments

The same image runs in dev, preprod and prod ([ADR-0022](adr/0022-environments-and-configuration.md)). What differs:

| | dev | preprod | prod |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` (the default if unset) | `preprod` | `prod` |
| Endpoints, credentials | defaults in `application-dev.yml` (localhost, Compose host ports) | env vars, secret files | env vars, secret files |
| Logs | plain text | JSON (ECS) | JSON (ECS) |
| API docs, Swagger UI | yes | yes | no |
| Health details | yes | yes | no |
| Eureka lease (renewal / expiry) | 5 s / 15 s | 10 s / 30 s | 10 s / 30 s |

Profile files of each application: `application.yml` (all environments), `application-dev.yml`,
`application-deployed.yml` (preprod and prod), `application-preprod.yml`, `application-prod.yml`.

## Settings

**Required** settings have no default outside dev. If one is missing, the application stops at startup and names
every missing one (`shop.required-settings`, checked by `platform/shop-config-check`).
🔒 marks a secret: provide it as a file, not an env var (see below).

### Services (catalog, orders, inventory)

| Setting | Required | Default | Meaning |
|---|---|---|---|
| `DB_URL` | ✔ | | JDBC URL, e.g. `jdbc:postgresql://db:5432/shop` |
| `DB_USERNAME` | ✔ | | database role = schema owner: `catalog` / `orders` / `inventory` |
| `DB_PASSWORD` 🔒 | ✔ | | password of that role |
| `DB_POOL_SIZE` | | 10 | Hikari pool size |
| `DB_CONNECTION_TIMEOUT_MS` | | 2000 | wait for a pooled connection before failing |
| `KAFKA_BOOTSTRAP_SERVERS` | ✔ | | `host:port,…` |
| `KAFKA_SECURITY_PROTOCOL` | | `PLAINTEXT` | e.g. `SASL_SSL` |
| `KAFKA_SASL_MECHANISM` | | `PLAIN` | e.g. `SCRAM-SHA-512` |
| `KAFKA_SASL_JAAS_CONFIG` 🔒 | | empty | JAAS line with the Kafka credentials, when SASL is used |
| `KAFKA_DELIVERY_TIMEOUT_MS` | | 30000 | give up a send; the outbox retries it |
| `SCHEMA_REGISTRY_URL` | ✔ | | Schema Registry base URL |
| `SCHEMA_REGISTRY_AUTH_SOURCE` | | `URL` | `URL`: credentials in the URL, if any; `USER_INFO`: from `SCHEMA_REGISTRY_USER_INFO` |
| `SCHEMA_REGISTRY_USER_INFO` 🔒 | | empty | `user:password` |
| `EUREKA_URL` | ✔ | | e.g. `http://discovery:8761/eureka/` |
| `EUREKA_ENABLED` | | true | `false` runs without a registry |
| `OAUTH2_ISSUER_URI` | ✔ | | token issuer the `iss` claim must match, e.g. `https://<keycloak-host>/realms/shop` (docs/adr/0023) |
| `OAUTH2_JWK_SET_URI` | ✔ | | signing keys of the issuer, e.g. `<issuer>/protocol/openid-connect/certs`; may be an internal address |
| `OUTBOX_RESUBMIT_INTERVAL` / `OUTBOX_RESUBMIT_MIN_AGE` | | 1m / 1m | retry of failed event publications |
| `PRODUCT_SEARCH_BULKHEAD` | | 8 | catalog only; concurrent product listings, keep below `DB_POOL_SIZE` |
| `LOG_LEVEL_SHOP` | | INFO | log level of `com.example` |

### API gateway

| Setting | Required | Default | Meaning |
|---|---|---|---|
| `EUREKA_URL` | ✔ | | registry the routes are resolved against |
| `REDIS_HOST` | ✔ | | Redis of the rate limiter |
| `REDIS_PORT` | | 6379 | |
| `REDIS_PASSWORD` 🔒 | | empty | empty: no authentication |
| `GATEWAY_CORS_ALLOWED_ORIGINS` | ✔ | | comma-separated browser origins: the web apps' URLs (dev: the Angular apps `http://localhost:3000,3001,3002` and the React apps `http://localhost:3010,3011,3012` and, through the gateway, `http://shop.localhost:9090`, `clerk.…`, `manager.…`) |
| `GATEWAY_FRONTENDS` | | empty | web apps served by host name ([ADR-0026](adr/0026-web-apps-through-the-gateway.md)): `host=url`, comma-separated, e.g. `shop.localhost=http://shop-web-react:8080`; dev: the React dev servers on 3010-3012; empty: none |
| `OAUTH2_ISSUER_URI` / `OAUTH2_JWK_SET_URI` | ✔ | | as for the services |
| `RATE_LIMIT_REPLENISH_RATE` / `RATE_LIMIT_BURST_CAPACITY` | | 20 / 40 | requests per second per client IP / at once |
| `LOG_LEVEL_SHOP` | | INFO | |

### Web apps (`frontend/*` and `frontend-react/*` containers)

Written into the app's `config.json` when the container starts, so one image serves every environment. Both URLs are
as the **browser** reaches them, not the container.

| Setting | Required | Default | Meaning |
|---|---|---|---|
| `API_URL` | | http://localhost:9090 | the API gateway |
| `OIDC_ISSUER` | | http://localhost:8180/realms/shop | the OpenID provider (Keycloak realm) |
| `OIDC_CLIENT_ID` | | the app's name | its public client: `shop-web`, `shop-clerk`, `shop-manager`, or `…-react` for the React versions |

Its origin must also be in the gateway's `GATEWAY_CORS_ALLOWED_ORIGINS` and in its Keycloak client's redirect URIs
and web origins.

### Discovery server

| Setting | Required | Default | Meaning |
|---|---|---|---|
| `EUREKA_HOSTNAME` | ✔ | | host name the registry announces |

### Data import (`scripts/import-data.sh`)

| Setting | Required | Default | Meaning |
|---|---|---|---|
| `CATALOG_URL` / `INVENTORY_URL` | | `http://localhost:8081` / `:8083` | services to import into |
| `TOKEN_URL` | | `http://localhost:8180/realms/shop/protocol/openid-connect/token` | token endpoint |
| `IMPORT_CLIENT_ID` | | `shop-import` | client with a superuser service account |
| `IMPORT_CLIENT_SECRET` 🔒 | | dev realm's secret | or the file `/run/secrets/IMPORT_CLIENT_SECRET` |

### Kafka topics and schemas (`docker/kafka/kafka-init.sh`)

`BROKER`, `SCHEMA_REGISTRY_URL`, `PARTITIONS` (3), `REPLICATION_FACTOR` (1; use 3 in preprod/prod).

## Providing settings

* **Env vars** for everything that is not secret. `config/environments/preprod.env.example` and
  `prod.env.example` list them. Copy one to `preprod.env` / `prod.env`, which git ignores.
* **Secret files:** a file named like the setting in `/run/secrets/` becomes that setting
  (`/run/secrets/DB_PASSWORD` → `DB_PASSWORD`). Use Docker secrets (`target: DB_PASSWORD`) or a Kubernetes Secret
  mounted at `/run/secrets`. `SECRETS_DIR` changes the directory. An env var of the same name also works, but it is
  visible in `docker inspect` and process listings.
* **Precedence:** env var > secret file > profile file > `application.yml`.

## Locally

* **IDE / `mvn spring-boot:run`:** nothing to set; the dev profile points at the Compose infrastructure's host ports.
* **Compose, dev:** `docker compose -f docker/docker-compose.yml up -d`.
* **Compose with another profile and secret files**, e.g. to try prod settings:

  ```bash
  mkdir -p config/secrets
  for s in catalog orders inventory; do printf '%s' $s > config/secrets/${s}_db_password; done  # = docker/postgres/init.sql
  printf '%s' import-dev-secret > config/secrets/import_client_secret  # = docker/keycloak/shop-realm.json
  SHOP_PROFILE=prod docker compose -f docker/docker-compose.yml -f docker/docker-compose.secrets.yml up -d
  ```

## Adding a setting

1. Use it as a placeholder in `application.yml`: `${MY_SETTING}` if required, `${MY_SETTING:default}` if not.
2. If required: add a dev value to `application-dev.yml` and the name to `shop.required-settings`.
3. Add it to the table above and to the `.env.example` files, or to the secrets list if it is a secret.
