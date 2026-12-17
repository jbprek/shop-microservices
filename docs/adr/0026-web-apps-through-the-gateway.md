# ADR-0026: The web apps through the API gateway, by host name

**Status:** Accepted. Extends ADR-0020 (gateway) and ADR-0024 (web apps).

## Context

Each web app was reached on its own port (3000-3002), and only the API went through the gateway. We want one
entry point for browsers too, so that a deployment exposes the gateway and Keycloak only, and the apps get stable
names instead of ports.

## Decision

* **Routing by host name**, not by path: each app keeps its root path, so nothing in the apps changes (base URL,
  router, Keycloak redirect URIs stay at `/`). Path routing (`/shop/`, `/clerk/` …) would need every app rebuilt for a
  sub-path.

  | App | Through the gateway | Directly (kept for development) |
  |---|---|---|
  | `frontend/shop-web` | http://shop.localhost:9090 | http://localhost:3000 |
  | `frontend/shop-clerk` | http://clerk.localhost:9090 | http://localhost:3001 |
  | `frontend/shop-manager` | http://manager.localhost:9090 | http://localhost:3002 |

  Browsers and curl resolve `*.localhost` to the local machine without any setup; deployed, these are DNS names.
* **The gateway moves from port 8080 to 9090.** The API and the Swagger UI are at http://localhost:9090.
* **`GATEWAY_FRONTENDS`**: `host=url`, comma-separated, e.g. `shop.localhost=http://shop-web:8080`. Empty (the
  default): the gateway serves no web apps. Compose points at the apps' nginx containers; the dev profile points at
  the Vite dev servers (3000-3002), so a gateway started from the IDE serves `npm run dev`.
* **`FrontendRoutes`**: a request whose `Host` (without port) is a configured host, and whose path is not the API's
  (`/api/**`, `/<service>/v3/api-docs`), goes to that app's server. API paths are routed by `GatewayRoutes` on every
  host. The apps' servers are not in Eureka, so the routes use fixed URLs. An unreachable app answers 503 like a
  service.
* **Security**: GET and HEAD on an app's host are public (the apps sign in themselves); the rules for `/api/**` come
  first, so the API needs its token on every host. Anything else is still denied by default.
* **No rate limiting for the apps' files.** A first page load fetches many files, which would use up the per-client
  budget (20/s, burst 40) that protects the API. nginx lets browsers cache the hashed files for a year.
* **The API URL stays absolute** (`API_URL=http://localhost:9090`), because one container serves both the direct port
  and the gateway host. A page from `shop.localhost:9090` therefore calls the API cross-origin: the three gateway
  hosts are added to `GATEWAY_CORS_ALLOWED_ORIGINS`, and to the redirect URIs, web origins and post-logout
  URIs of the apps' Keycloak clients.

## Consequences

* One place for TLS, headers and access logs for the web apps, and only two ports to expose: the gateway and
  Keycloak.
* Static files go through the gateway's virtual threads; with caching this is a small load next to the API.
* Every gateway host needs a DNS name, a CORS origin and Keycloak URIs per environment.
* **Possible next step:** make the API same-origin (`apiUrl` relative, with
  `/api` proxied by nginx and Vite on the direct ports too), which would drop CORS for gateway-served apps.
