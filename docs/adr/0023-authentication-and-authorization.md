# ADR-0023: Authentication and authorization

**Status:** Accepted.

## Context

Every endpoint was open, and the customer of an order was whatever `customerId` the caller sent. The shop needs four
kinds of callers:

* **user**: a customer, using a future web app;
* **clerk**: maintains the catalog and stock;
* **manager**: a clerk who also sees and manages every customer's orders;
* **superuser**: everything, including the CSV imports (ADR-0019).

## Decision

* **Keycloak issues the tokens (OpenID Connect, JWT).** Docker Compose runs it with the realm `shop`, imported from
  `docker/keycloak/shop-realm.json`. The realm holds:
  * the realm roles `user`, `clerk`, `manager` and `superuser`;
  * the client `shop-web`: public, authorization code + PKCE, for the future web app (built in ADR-0024, with `shop-clerk` and `shop-manager`);
  * the client `shop-cli`: password grant, for development scripts only;
  * the client `shop-import`: client credentials; its service account is a superuser, used by `import-data.sh`;
  * dev users, whose password is their user name.
* **Customers sign up themselves; staff are created by an admin.**
  * Keycloak's login page offers registration. Every new account gets the `user` role through the realm's default
    role `default-roles-shop`, so a customer can order right after signing up. Users manage their own profile and
    password in Keycloak's Account Console.
  * Clerks, managers and superusers are created in the admin console. The default role gives them `user` too; an
    admin removes it unless they should also be customers. The dev users imported from the realm file keep exactly
    the roles listed there.
  * Brute-force protection is on, since the sign-up page is open to anyone.

  The applications only know the standard settings `OAUTH2_ISSUER_URI` and `OAUTH2_JWK_SET_URI`, so another OIDC
  provider that puts the roles in the same claim can replace Keycloak.
* **Tokens are checked at the gateway and in every service.**
  * Each is an OAuth2 resource server and checks signature, expiry and issuer.
  * The gateway checks *who* is calling: everything except browsing the catalog and the API docs needs a valid
    token. It forwards the `Authorization` header unchanged.
  * The services check *what* the caller may do, so a service is protected on its own when called directly.
* **Shared setup in `platform/shop-security`:**
  * maps Keycloak's `realm_access.roles` to `ROLE_USER`, `ROLE_CLERK`, … and ignores Keycloak's own roles;
  * holds the role hierarchy in one place in code: `SUPERUSER > MANAGER > CLERK` and `SUPERUSER > USER`;
  * keeps the applications stateless, without sessions or CSRF (bearer tokens only);
  * answers 401 and 403 with RFC 9457 problem details;
  * keeps health, info and the API docs public;
  * denies by default: a path without a rule is refused.

  Each application only declares its own path rules, in `adapter/in/web/SecurityConfiguration`.
* **Access:**

  | Endpoint | Anonymous | user | clerk | manager | superuser |
  |---|---|---|---|---|---|
  | `GET /api/products/**`, `/api/categories/**` | ✔ | ✔ | ✔ | ✔ | ✔ |
  | Create a product or category, change a price, discontinue | | | ✔ | ✔ | ✔ |
  | `/api/inventory/**` | | | ✔ | ✔ | ✔ |
  | `POST /api/orders` | | ✔ | | | ✔ |
  | `GET /api/orders/{id}`, `GET /api/orders`, cancel | | own orders | | all | all |
  | `POST /api/orders/{id}/complete` | | | | ✔ | ✔ |
  | `GET /api/orders/search` (all orders, by status and customer name; ADR-0024) | | | | ✔ | ✔ |
  | `POST /api/imports/**` | | | | | ✔ |

* **The customer is the caller.** `customerId` is the token's subject (`sub`), not a request field: `POST
  /api/orders` no longer accepts it.
  * A customer's `GET /api/orders` returns their own orders. A manager names the customer (`?customerId=`).
  * Someone else's order answers 404, not 403, so order ids cannot be probed.
  * This check is in the web adapter of orders. The domain and its ports are unchanged.
* **Issuer and keys are separate settings.** Keycloak's `KC_HOSTNAME` makes every token's `iss`
  `http://localhost:8180/realms/shop`, also when a container requests it through `keycloak:8080`. The applications
  check `iss` against `OAUTH2_ISSUER_URI` but fetch the signing keys from `OAUTH2_JWK_SET_URI`, which can be an
  internal address. In a deployed environment both are normally the provider's public URLs.

## Consequences

* **API change:** `POST /api/orders` takes no `customerId`, and every write or order call needs
  `Authorization: Bearer <token>`. The scripts sign in:
  * `smoke-test.sh` with the dev users;
  * `import-data.sh` with the `shop-import` client credentials; its secret comes from `IMPORT_CLIENT_SECRET` or
    `/run/secrets/IMPORT_CLIENT_SECRET`.
* **Customer ids** are Keycloak user ids (UUIDs) instead of names like `alice`. Orders placed before this change
  keep their old `customerId` and belong to no login.
* **Staff are not customers.** A clerk or manager who also orders needs the `user` role as well.
* **No service-to-service tokens.** The services talk only through Kafka.
* **Tests** sign in with `spring-security-test`'s `jwt()` and the real role converter (`Tokens` in each service). Tests
  over real HTTP use a mocked `JwtDecoder`. One `*SecurityTests` class per service walks the table above.
* **Not covered yet:**
  * Eureka, Kafka (its SASL settings exist, ADR-0022), kowl and actuator endpoints other than health and info are not
    behind tokens; they are meant for the internal network only.
  * Keycloak runs in development mode, with its own in-container database and without TLS. A deployed Keycloak, or
    another provider, needs its own database, TLS and real users.
  * Registration sends no email: there is no email verification and no "forgot password" (no mail server). Before
    going live, configure SMTP and turn both on, set a password policy, and consider a captcha or terms page.
  * Audience (`aud`) checks: any client of the realm can call the APIs.
  * Rate limiting is still per client IP, not per user.

## Alternatives considered

* **Spring Authorization Server as our own module:** more code and user storage to own, for what a standard
  identity provider already does.
* **Checks only at the gateway:** simpler, but every service would trust anything that reaches it.
