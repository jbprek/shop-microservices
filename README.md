# Shop Microservices

The [DDD modular monolith](docs/migration-from-modular-monolith.md) (products, orders, inventory) split into
**three independently deployable services** that collaborate only through **Kafka events**.

| Concern | Technology |
|---|---|
| Services | Spring Boot 4.1, Java 25 with **virtual threads** ([ADR-0021](docs/adr/0021-virtual-threads.md)), one schema + role per service in a shared PostgreSQL ([ADR-0018](docs/adr/0018-shared-postgres-schema-per-service.md)) |
| Architecture inside each service | Hexagonal (ports & adapters) + DDD, expressed and verified with **jMolecules 2025.0** |
| Reliable publishing | **Spring Modulith 2.1** Event Publication Registry = transactional outbox, externalized to **Kafka** |
| Reliable consuming | Idempotent consumer (inbox table), retries + per-service dead-letter topics |
| Cross-service workflow | Choreographed **saga** for stock reservation |
| Contracts | `shop-event-contracts` records (Published Language); **Avro** on the wire, schemas in **Confluent Schema Registry** (`shop-event-avro`) |
| Edge | **Spring Cloud Gateway** (WebMVC, virtual threads) as single entry point: routing via **Eureka** discovery, per-client rate limiting (Redis), CORS, correlation ids ([ADR-0020](docs/adr/0020-gateway-and-discovery.md)) |
| Security | **Keycloak** (OpenID Connect) issues JWTs; the gateway and every service are OAuth2 resource servers with the roles user, clerk, manager, superuser ([ADR-0023](docs/adr/0023-authentication-and-authorization.md)) |
| Web apps | **Angular 22** + Angular Material 3, one app per role: customers, clerks, managers; OIDC code flow + PKCE ([ADR-0024](docs/adr/0024-web-frontends.md), [frontend/](frontend/README.md)). The same apps in **React** + MUI (plain JavaScript), alongside ([ADR-0025](docs/adr/0025-react-frontends.md), [frontend-react/](frontend-react/README.md)) |
| API docs | springdoc-openapi 3.1: Swagger UI per service, and one for all services in the gateway |
| Container images | Services: built by Spring Boot with Cloud Native Buildpacks (`spring-boot:build-image`), no Dockerfile. Web apps: nginx images built by Compose |
| Runtime | Docker Compose in `docker/`: Confluent Kafka 8.3 (KRaft) + Schema Registry, `kafka-init` (topics + schemas), 1× Postgres, Keycloak, Eureka, gateway + Redis, the web apps, kowl (Redpanda Console) |

```mermaid
flowchart LR
    client((Client))
    GW[API gateway<br/>rate limit, CORS, X-Request-Id]
    EU[(Eureka)]
    subgraph catalog-service
      C[Catalog API] --- CDB[(catalog db)]
    end
    subgraph orders-service
      O[Orders API] --- ODB[(orders db<br/>+ product replica)]
    end
    subgraph inventory-service
      I[Inventory API] --- IDB[(inventory db)]
    end
    K{{Kafka}}
    client --> GW
    GW -- "lb://" --> C & O & I
    GW -. looks up .-> EU
    C & O & I -. register .-> EU
    C -- "shop.catalog.products.v1" --> K
    O -- "shop.orders.orders.v1" --> K
    I -- "shop.inventory.reservations.v1" --> K
    K -- product events --> O
    K -- ProductRegistered --> I
    K -- OrderPlaced / OrderCancelled --> I
    K -- StockReserved / StockReservationFailed --> O
```

Clients go through the gateway, which finds the service instances in Eureka. No service calls another over HTTP. Each owns its data and its topic, and keeps working while the others are down.

---

## Quick start

Requirements: Docker (with Compose), JDK 25 and Maven 3.9. Spring Boot builds the images on the host.

```bash
mvn -DskipTests spring-boot:build-image                            # builds shop/{catalog,orders,inventory}-service images
docker compose -f docker/docker-compose.yml up -d                  # starts everything, building the web apps the first time (kafka-init creates topics + registers schemas first, data-import seeds sample data)
./scripts/smoke-test.sh                                            # walks through the whole flow via the gateway: categories, product, stock, orders (needs curl + jq)
docker compose -f docker/docker-compose.yml logs kafka-init        # topics created, schemas registered
docker compose -f docker/docker-compose.yml logs data-import       # sample categories, products and stock imported
docker compose -f docker/docker-compose.yml down -v                # stop and remove data
```

| Tool | URL |
|---|---|
| **Shop** for customers: browse, order, follow orders (sign in as `alice`, or sign up) | http://localhost:3000 |
| **Clerk app**: products, categories, stock (`clara`) | http://localhost:3001 |
| **Manager app**: order overview and search, complete / cancel, plus the clerk screens (`mike`) | http://localhost:3002 |
| The same three apps in React (start with `--profile react`), through the gateway ([ADR-0026](docs/adr/0026-web-apps-through-the-gateway.md)) | http://shop.localhost:9090, http://clerk.localhost:9090, http://manager.localhost:9090 (directly: http://localhost:3010, :3011, :3012) |
| **API gateway**: all APIs, e.g. `/api/products` | http://localhost:9090 |
| Swagger UI of all services (through the gateway) | http://localhost:9090/swagger-ui.html |
| Keycloak: realm `shop`, users and roles (admin console: `admin` / `admin`) | http://localhost:8180 |
| Eureka dashboard: registered instances | http://localhost:8761 |
| kowl (Redpanda Console): topics, Avro messages, schemas, consumer groups | http://localhost:8090 |
| Schema Registry REST API, e.g. `/subjects` | http://localhost:8085 |
| Kafka for clients on the host | `localhost:29092` |

Compose only runs the service images; after changing code, rebuild the image first. See
[Build container images](docs/developer-guide.md#build-container-images). The web apps are rebuilt with
`docker compose -f docker/docker-compose.yml up -d --build shop-web` (or `shop-clerk`, `shop-manager`); to work on
them with live reload, see [frontend/README.md](frontend/README.md). The React versions start with
`docker compose -f docker/docker-compose.yml --profile react up -d` ([frontend-react/README.md](frontend-react/README.md)).

Each service is also reachable directly, without the gateway:

| Service | API | Swagger UI | Postgres schema / role (`localhost:5433/shop`) |
|---|---|---|---|
| catalog-service | http://localhost:8081/api/products, http://localhost:8081/api/categories | http://localhost:8081/swagger-ui.html | `catalog` |
| orders-service | http://localhost:8082/api/orders | http://localhost:8082/swagger-ui.html | `orders` |
| inventory-service | http://localhost:8083/api/inventory | http://localhost:8083/swagger-ui.html | `inventory` |
| Kafka | `localhost:29092` | | |

Build and test on the host:

```bash
mvn verify                                   # all modules: unit, architecture, embedded-Kafka integration tests
mvn -pl services/orders-service -am verify   # one service plus the libraries it needs
```

`mvn verify` also writes a JaCoCo coverage report per module to `<module>/target/site/jacoco/index.html`
and fails if a module falls below the coverage minimums (`jacoco.line.minimum` / `jacoco.branch.minimum` in the
parent `pom.xml`, overridable per module or with `-D`). Use `-Djacoco.skip=true` to skip coverage for a quick local run.
JPA entities (`entity` packages), DTOs (`dto` packages) and the integration events are excluded from coverage.

Run a single service from the IDE against the Compose infrastructure:
`docker compose -f docker/docker-compose.yml up -d kafka-init postgres discovery-server`, then start
`OrdersServiceApplication` (defaults point to `localhost`). Without Eureka, set `EUREKA_ENABLED=false`.

---

## Signing in

Browsing the catalog needs no login; everything else needs a bearer token from Keycloak
([ADR-0023](docs/adr/0023-authentication-and-authorization.md)). The web apps sign in through Keycloak's login page
([ADR-0024](docs/adr/0024-web-frontends.md)). The dev realm has one user per role, and each password equals the user
name:

| User | Role | May |
|---|---|---|
| `alice`, `bob` | user (customer) | place orders; see and cancel **their own** orders ([shop](http://localhost:3000)) |
| `clara` | clerk | maintain categories, products and stock ([clerk app](http://localhost:3001)) |
| `mike` | manager | clerk + search, cancel and complete **every** order ([manager app](http://localhost:3002)) |
| `sam` | superuser | everything, including the CSV imports |

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=shop-cli -d username=alice -d password=alice \
  http://localhost:8180/realms/shop/protocol/openid-connect/token | jq -r .access_token)
curl -H "Authorization: Bearer $TOKEN" http://localhost:9090/api/orders          # alice's orders
```

**New customers sign up themselves** with **Sign up** in the [shop](http://localhost:3000) (Keycloak's registration
page) and get the `user` role straight away. Users change their own profile and password under **Account settings**
in the apps (http://localhost:8180/realms/shop/account). Staff accounts are created in the admin console (Users → Add user, then
Role mapping); remove `user` from them unless they are also customers. There is no email yet, so no verification and
no "forgot password".

The order's customer is the token's subject (alice's Keycloak user id), so `POST /api/orders` takes only the
`items`. In Swagger UI, paste the token under **Authorize**. Missing or invalid tokens get `401`, and a role that is
too low gets `403`. Another customer's order answers `404`.

---

## Importing data

Categories, products and stock can be imported from CSV, for the initial load and for later batch updates
([ADR-0019](docs/adr/0019-csv-data-import.md)). `scripts/import-data.sh <dir>` runs two steps:

1. **Catalog:** `categories*.csv`, then `products*.csv`.
2. **Stock**, after the catalog: `stock*.csv`, repeated until inventory has received the new products' events.

| File | Columns | Effect |
|---|---|---|
| `categories*.csv` | `path`, e.g. `Hardware > Peripherals > Mouse` | creates missing categories |
| `products*.csv` | `sku,name,price,currency,category` + optional `imageUrl,description,status` | upsert by SKU: registers new products, changes prices, discontinues (`status=DISCONTINUED`) |
| `stock*.csv` | `sku,onHand` | sets stock on hand to the counted quantity |

```bash
./scripts/import-data.sh docker/import          # the sample data; needs only curl
./scripts/import-data.sh ~/price-update         # a batch update: only the files present are imported
curl -H "Authorization: Bearer $TOKEN" -H 'Content-Type: text/csv' \
  --data-binary @products.csv http://localhost:8081/api/imports/products   # $TOKEN of a superuser (sam)
```

Imports need the **superuser** role. The script signs in with the `shop-import` client's credentials (settings in
[configuration.md](docs/configuration.md)).

Imports are idempotent: rows already matching are reported as `unchanged`. Bad rows are reported with their row
number and do not stop the others. On a new Compose stack, `data-import` seeds the system from `docker/import/` once;
it skips when the catalog already has products. Renaming or re-categorising existing products is not supported and
reported as a warning.

---

## The catalog: products in a category tree

Categories form a tree of any depth. Every product belongs to exactly one **leaf** category (one with no children);
only that leaf is stored, and the full path is derived. A category that already has products cannot get children.
See [ADR-0013](docs/adr/0013-category-tree.md).

```bash
# Hardware > Peripherals > Mouse
curl -X POST localhost:8081/api/categories -H 'Content-Type: application/json' -d '{"name":"Hardware"}'
curl -X POST localhost:8081/api/categories -H 'Content-Type: application/json' -d '{"name":"Peripherals","parentId":"<hardware-id>"}'
curl -X POST localhost:8081/api/categories -H 'Content-Type: application/json' -d '{"name":"Mouse","parentId":"<peripherals-id>"}'

curl -X POST localhost:8081/api/products -H 'Content-Type: application/json' -d '{
  "sku":"MOUSE-001", "name":"Wireless mouse", "price":24.90, "currency":"EUR", "categoryId":"<mouse-id>",
  "imageUrl":"https://cdn.example.com/img/mouse-001.jpg", "description":"2.4 GHz, 3 buttons" }'
```

A product response carries the path as data and as text:

```json
"categoryId": "<mouse-id>",
"categoryPath": [ {"id": "<hardware-id>", "name": "Hardware"}, {"id": "<peripherals-id>", "name": "Peripherals"},
                  {"id": "<mouse-id>", "name": "Mouse"} ],
"categoryPathName": "Hardware > Peripherals > Mouse"
```

| Request | Result |
|---|---|
| `GET /api/categories`, `GET /api/categories/{id}` | categories, each with `path` and `pathName` |
| `GET /api/categories/{id}/children` | the direct children of a category |
| `GET /api/products?categoryId={id}` | products in that category **or any category below it** (`Hardware` finds the mouse) |
| `GET /api/products?page=0&size=20` | product listings are **paged** and ordered by name; works with or without `categoryId` |

A listing returns one page; `size` is 1–100 (default 20), `page` starts at 0. Asking past the last page gives an
empty `content`. See [ADR-0015](docs/adr/0015-paged-product-listing.md).

```json
{ "content": [ { "id": "…", "name": "Mouse", "categoryPathName": "Hardware > Peripherals > Mouse", … } ],
  "page": 0, "size": 20, "totalElements": 42, "totalPages": 3, "hasNext": true }
```

Category, image URL and description stay inside the catalog; the product events do not carry them.

---

## The order flow (saga)

```mermaid
sequenceDiagram
    participant C as Client
    participant O as orders-service
    participant K as Kafka
    participant I as inventory-service
    C->>O: POST /api/orders
    O->>O: Order PLACED + OrderPlaced in outbox (1 DB tx)
    O-->>C: 201 {status: PLACED}
    O->>K: OrderPlaced (after commit)
    K->>I: OrderPlaced
    I->>I: reserve all lines or none + reply in outbox (1 DB tx)
    I->>K: StockReserved | StockReservationFailed
    K->>O: reply
    O->>O: CONFIRMED | REJECTED + event in outbox
    C->>O: GET /api/orders/{id} → CONFIRMED
```

Cancelling a `PLACED` or `CONFIRMED` order publishes `OrderCancelled`; inventory releases the reservation.

---

## Repository layout

```
shop-microservices/
├── pom.xml                         reactor + version alignment (Boot, Modulith, jMolecules, springdoc), image config
├── platform/
│   ├── shop-shared-kernel/         Money, DomainException, ResourceNotFoundException, Page
│   ├── shop-event-contracts/       integration events (records) + topic names
│   ├── shop-event-avro/            Avro schemas (.avsc), generated classes, Kafka serializer/deserializer
│   ├── shop-config-check/          stops startup when a required setting is missing
│   └── shop-security/              OAuth2 resource-server setup: Keycloak roles, role hierarchy, 401/403 problem details
├── services/
│   ├── catalog-service/            com.example.shop.catalog.{domain,application,port,adapter} + category tree
│   ├── orders-service/             … + product replica, saga replies
│   └── inventory-service/          … + StockAllocation domain service
├── infrastructure/
│   ├── discovery-server/           Eureka registry
│   └── api-gateway/                Spring Cloud Gateway (WebMVC): routes, rate limiting, CORS, correlation ids, Swagger UI
├── frontend/                       Angular apps, one per role (frontend/README.md)
│   ├── shop-web/                   customers: catalog, cart, checkout, my orders (port 3000)
│   ├── shop-clerk/                 clerks: products, categories, stock (port 3001)
│   └── shop-manager/               managers: orders overview and search + the clerk screens (port 3002)
├── frontend-react/                 the same three apps in React + MUI, ports 3010-3012 (frontend-react/README.md)
├── docker/
│   ├── docker-compose.yml          full system; services run the images built by spring-boot:build-image, web apps are built here
│   ├── kafka/kafka-init.sh         creates topics + dead-letter topics, registers the Avro schemas
│   ├── postgres/init.sql           one schema + login role per service
│   └── import/                     sample data (categories, products, stock), seeded by data-import
├── scripts/
│   ├── smoke-test.sh
│   └── import-data.sh              CSV import: catalog first, then stock
└── docs/
```

Inside every service (identical shape):

```
adapter/in/web/          @PrimaryAdapter   REST controllers (incl. CSV import), OpenAPI, error handling
adapter/in/messaging/    @PrimaryAdapter   @KafkaListener → primary ports, inbox, DLT config
  entity/                                  inbox JPA entity
port/in/                 @PrimaryPort      use-case interfaces
  dto/                                     use-case DTOs (views, commands)
application/             @Application      application services (transactions, publish events)
domain/                  @Application      aggregates, value objects, domain services
port/out/                @SecondaryPort    repositories, replica storage
  dto/                                     data passed through secondary ports
adapter/out/persistence/ @SecondaryAdapter JPA repositories, entity ↔ domain mappers
  entity/                                  JPA entities
adapter/out/messaging/   @SecondaryAdapter outbox → Kafka routing, topic creation
```

---

## Documentation

| Document | Content |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Service landscape, context map, hexagon per service, consistency model, failure scenarios and resilience |
| [docs/messaging.md](docs/messaging.md) | Topics, event catalogue, outbox → Kafka, inbox, ordering, dead letters, contract evolution |
| [docs/domain-model.md](docs/domain-model.md) | Ubiquitous language, aggregates, invariants, state machines |
| [docs/configuration.md](docs/configuration.md) | Environments (dev, preprod, prod), every setting, secrets |
| [docs/developer-guide.md](docs/developer-guide.md) | Recipes (new event, new consumer, new service), testing, troubleshooting |
| [docs/migration-from-modular-monolith.md](docs/migration-from-modular-monolith.md) | What changed and why, mapping monolith → services |
| [frontend/README.md](frontend/README.md) | The web apps: running, testing, building, container settings |
| [frontend-react/README.md](frontend-react/README.md) | The React versions of the web apps |
| [docs/adr/](docs/adr) | Architecture Decision Records |
