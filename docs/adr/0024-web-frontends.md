# ADR-0024: Web frontends per role

**Status:** Accepted. React versions of the same apps: [ADR-0025](0025-react-frontends.md).

## Context

The services were only usable through curl, Swagger UI and the scripts. Three kinds of people work with the shop
(ADR-0023): customers (`user`), clerks who maintain the catalog and stock, and managers who also handle every order.
Their tasks barely overlap: a customer browses and orders; a clerk edits tables of products and stock; a manager
works through orders. Managers could also not find orders: `GET /api/orders` needs a customer id, and an order only
recorded the customer's Keycloak id, not a name.

## Decision

* **Three Angular apps, one per role**, in `frontend/`:

  | App | Port | Keycloak client | Needs role | Screens |
  |---|---|---|---|---|
  | `shop-web` | 3000 | `shop-web` | – / `user` to order | catalog with category tree, product, cart, checkout, my orders (with cancel), sign up |
  | `shop-clerk` | 3001 | `shop-clerk` | `clerk` | products (register, change price, discontinue), category tree, stock (receive goods) |
  | `shop-manager` | 3002 | `shop-manager` | `manager` | overview (orders per status), orders (search, complete, cancel), plus the clerk screens |

  * They are **separate projects without a shared library**: each builds, tests and deploys on its own, like the
    services. The price is duplicated code: the `core/` folder (configuration, sign-in, guards, error handling) and
    the clerk screens, which the manager app contains as a copy. A change there has to be made in each app.
  * **Angular 22** (standalone components, signals, zoneless), **Angular Material 3** for the components, Vitest
    for unit tests.
* **Sign-in:** OpenID Connect authorization code flow with PKCE, through `angular-auth-oidc-client`, a generic OIDC
  library (not Keycloak's adapter, so the provider can change as in ADR-0023).
  * Each app is its own public Keycloak client with its own redirect URIs. Refresh tokens keep the session alive.
  * The bearer token is sent only to the API URL (`secureRoutes`), never to other hosts such as product images.
  * A route guard checks the app's role in `realm_access.roles`, with the same hierarchy as the services
    (superuser > manager > clerk, superuser > user). A signed-in user without it sees "No access". This only shapes
    the UI; the gateway and the services still decide (ADR-0023).
  * Customers sign up from the shop (`prompt=create` opens Keycloak's registration page).
* **Runtime configuration.** Each app reads `config.json` (`apiUrl`, `issuer`, `clientId`) before it starts, so one
  build serves every environment (ADR-0022). The container writes the file from `API_URL`, `OIDC_ISSUER` and
  `OIDC_CLIENT_ID` when it starts.
* **Images:** a Dockerfile per app, a Node build stage and `nginx` serving the files (SPA fallback to `index.html`,
  hashed files cached for a year, `index.html` and `config.json` never). These are the only images not built by
  buildpacks (ADR-0014): there is no JVM, and Compose builds them with `build:`.
* **The browser calls the gateway directly**, cross-origin; the gateway's CORS list holds the three origins. No
  proxy in nginx, so the apps need nothing but static hosting.
* **Order search for managers** (orders-service): `GET /api/orders/search?status=&customer=&page=&size=`, newest
  first, manager or above. Orders now keep the customer's name: `customerName` is the token's
  `preferred_username` when the order is placed (`V2__order_customer_name.sql`). Older orders have none.

## Consequences

* The shop can be used without curl: customers order and follow their orders; staff maintain the catalog and stock;
  managers complete or cancel orders.
* Three more things to build and deploy, each with its own `npm ci`. Node (see `frontend/README.md`) is needed only to
  work on the apps; the images build without it on the host.
* The customer name is a snapshot: a renamed Keycloak user keeps the old name on earlier orders. It is not part of
  the `OrderPlaced` event.
* The order overview counts orders with one search request per status (`size=1`, reading `totalElements`): five
  small queries instead of a dedicated statistics endpoint.
* Tokens live in the browser's session storage (the library's default). Any script injected into the app could read
  them; Angular's template escaping and the absence of third-party scripts keep that risk low. A backend-for-frontend
  holding the tokens server-side would remove it, at the cost of a server per app.
* **Not covered yet:** end-to-end browser tests, translations (the UI is English), and a content security policy in
  nginx.
