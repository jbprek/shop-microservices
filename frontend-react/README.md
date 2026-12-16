# Web frontends (React)

The React versions of the three web apps, in plain JavaScript (JSX), ([ADR-0025](../docs/adr/0025-react-frontends.md)): the same screens as the
Angular apps in [../frontend](../frontend/README.md), on their own ports and Keycloak clients, so both can run at
once. Each is its own project.

| App | URL | Sign in as | For |
|---|---|---|---|
| [shop-web](shop-web) | http://localhost:3010 | anyone; `alice` to order, or sign up | customers: catalog, cart, checkout, my orders |
| [shop-clerk](shop-clerk) | http://localhost:3011 | `clara` | clerks: products, categories, stock |
| [shop-manager](shop-manager) | http://localhost:3012 | `mike` | managers: order overview and search, complete / cancel, plus the clerk screens |

Passwords equal the user names (dev realm, see the main README). `sam` (superuser) can use all three.

## Running

**In Docker**, with the rest of the system: `docker compose -f docker/docker-compose.yml --profile react up -d` (builds
the images the first time). After changing an app:
`docker compose -f docker/docker-compose.yml --profile react up -d --build shop-clerk-react`.

**For development**, with hot reload: start the system in Docker (without `--profile react`), then

```bash
source ~/.nvm/nvm.sh        # Node 26 (nvm install 26)
cd frontend-react/shop-web
npm ci
npm run dev                 # Vite on the app's port (3010, 3011, 3012)
```

`public/config.json` points at the gateway (http://localhost:9090) and Keycloak (http://localhost:8180). The
Keycloak clients only accept their app's own port, so Vite is pinned to it (`strictPort`).

The gateway also serves the apps by host name ([ADR-0026](../docs/adr/0026-web-apps-through-the-gateway.md)): in
Compose http://shop.localhost:9090, http://clerk.localhost:9090 and http://manager.localhost:9090. A gateway started
from the IDE (dev profile) sends those hosts to the dev servers above, so `npm run dev` is reachable there too.

## Testing and building

```bash
npm test -- --run           # unit and component tests (Vitest + Testing Library, jsdom)
npm run build               # production build into dist/ (no type checking: plain JavaScript)
npm run lint                # oxlint, including no-undef for misspelled names
npm run format              # prettier
docker build -t shop/shop-web-react .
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
  them in every app (and in the Angular version, while both exist).

## Container settings

| Variable | Default | Meaning |
|---|---|---|
| `API_URL` | http://localhost:9090 | the gateway, as the browser reaches it |
| `OIDC_ISSUER` | http://localhost:8180/realms/shop | the OpenID provider, as the browser reaches it |
| `OIDC_CLIENT_ID` | `<app>-react` | its Keycloak client |

The gateway must list the app's origin in `GATEWAY_CORS_ALLOWED_ORIGINS`, and the Keycloak client must allow its
URL as redirect URI and web origin.
