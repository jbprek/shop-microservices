# Web frontends

The three web apps, one per role, in React + MUI and plain JavaScript (JSX)
([ADR-0024](../docs/adr/0024-web-frontends.md)). Each is its own project.

| App | URL (through the gateway) | Directly | Sign in as | For |
|---|---|---|---|---|
| [shop-web](shop-web) | http://shop.localhost:9090 | http://localhost:3000 | anyone; `alice` to order, or sign up | customers: catalog, cart, checkout, my orders |
| [shop-clerk](shop-clerk) | http://clerk.localhost:9090 | http://localhost:3001 | `clara` | clerks: products, categories, stock |
| [shop-manager](shop-manager) | http://manager.localhost:9090 | http://localhost:3002 | `mike` | managers: order overview and search, complete / cancel, plus the clerk screens |

Passwords equal the user names (dev realm, see the main README). `sam` (superuser) can use all three.

## Running

**In Docker**, with the rest of the system: `docker compose -f docker/docker-compose.yml up -d` (builds the images
the first time). After changing an app: `docker compose -f docker/docker-compose.yml up -d --build shop-clerk`.

**For development**, with hot reload: start the system in Docker, stop the app's container
(`docker compose -f docker/docker-compose.yml stop shop-web`) so its port is free, then

```bash
source ~/.nvm/nvm.sh        # Node 26 (nvm install 26)
cd frontend/shop-web
npm ci
npm run dev                 # Vite on the app's port (3000, 3001, 3002)
```

`public/config.json` points at the gateway (http://localhost:9090) and Keycloak (http://localhost:8180). The
Keycloak clients only accept their app's own port, so Vite is pinned to it (`strictPort`).

The gateway serves the apps by host name ([ADR-0026](../docs/adr/0026-web-apps-through-the-gateway.md)): in
Compose it sends http://shop.localhost:9090, http://clerk.localhost:9090 and http://manager.localhost:9090 to the
apps' containers. A gateway started from the IDE (dev profile) sends them to the dev servers above instead.

## Testing and building

```bash
npm test -- --run           # unit and component tests (Vitest + Testing Library, jsdom)
npm run build               # production build into dist/ (no type checking: plain JavaScript)
npm run lint                # oxlint, including no-undef for misspelled names
npm run format              # prettier
docker build -t shop/shop-web .
```

## Inside an app

```
public/config.json        runtime configuration (apiUrl, issuer, clientId); replaced in the container
src/main.jsx              loads config.json, then renders the providers and the router
src/router.jsx            routes; pages are loaded on demand, staff routes behind RequireRole
src/core/                 configuration, sign-in (auth.js, session.js, RequireRole), fetch wrapper (http.js),
                          API hooks (api.js, TanStack Query), the API's shapes as JSDoc (models.js), errors,
                          snackbar, theme
src/<feature>/            pages, dialogs and their tests (*.test.js[x])
src/test/                 test setup and helpers (renderRoutes with a fake API, fake sessions)
docker/                   nginx.conf, and the start script that writes config.json
```

* **JavaScript with JSDoc:** shapes such as `Order` or `Product` are `@typedef`s in `core/models.js`; refer to them
  as `@param {import('../core/models').Order} order`. `jsconfig.json` gives the editor completion from them. They
  are not checked, so keep them in step with the code; the tests are what catches mistakes.
* **Sign-in:** `core/auth.js` configures `oidc-client-ts` (code flow + PKCE); `useSession()` gives the user, roles,
  login, sign-up (customers only) and logout. `RequireRole` sends visitors to Keycloak and users without the role to
  "No access". After the login page the app returns to where the user was going.
* **Calls:** `core/http.js` is the only code that calls the API; it adds the token and turns problem details into
  `ApiError`. The query client shows errors in a snackbar unless a query or mutation sets `meta: { quiet: true }`.
* **State in the URL:** filters, page and the selected order are search parameters, so reloads and links keep them.
* The `core/` folder is copied between the apps, and shop-manager contains a copy of shop-clerk's screens. Change
  them in every app.

## Container settings

| Variable | Default | Meaning |
|---|---|---|
| `API_URL` | http://localhost:9090 | the gateway, as the browser reaches it |
| `OIDC_ISSUER` | http://localhost:8180/realms/shop | the OpenID provider, as the browser reaches it |
| `OIDC_CLIENT_ID` | the app's name, e.g. `shop-web` | its Keycloak client |

The gateway must list the app's origin in `GATEWAY_CORS_ALLOWED_ORIGINS`, and the Keycloak client must allow its
URL as redirect URI and web origin.
