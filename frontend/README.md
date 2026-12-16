# Web frontends

Three Angular apps, one per role ([ADR-0024](../docs/adr/0024-web-frontends.md)). Each is its own project.

| App | URL | Sign in as | For |
|---|---|---|---|
| [shop-web](shop-web) | http://localhost:3000 | anyone; `alice` to order, or sign up | customers: catalog, cart, checkout, my orders |
| [shop-clerk](shop-clerk) | http://localhost:3001 | `clara` | clerks: products, categories, stock |
| [shop-manager](shop-manager) | http://localhost:3002 | `mike` | managers: order overview and search, complete / cancel, plus the clerk screens |

Passwords equal the user names (dev realm, see the main README). `sam` (superuser) can use all three.

## Running

**In Docker**, with the rest of the system: `docker compose -f docker/docker-compose.yml up -d` builds the images the
first time. After changing an app: `docker compose -f docker/docker-compose.yml up -d --build shop-clerk`.

**For development**, with live reload: start the system in Docker without the app you work on, then

```bash
source ~/.nvm/nvm.sh        # Node 26 (nvm install 26)
cd frontend/shop-web
npm ci
npm start                   # ng serve on its port (3000, 3001, 3002); same port as the container, so stop that first
```

`public/config.json` points at the gateway (http://localhost:9090) and Keycloak (http://localhost:8180). The
Keycloak clients only accept their app's own port.

## Testing and building

```bash
npm test -- --watch=false   # unit tests (Vitest, headless)
npm run build               # production build into dist/
npx prettier --write src    # formatting
docker build -t shop/shop-web .
```

## Inside an app

```
public/config.json      runtime configuration (apiUrl, issuer, clientId); replaced in the container
src/main.ts             loads config.json, then starts the app
src/app/core/           configuration, sign-in (Session, role guard), API services, models, error snackbar
src/app/<feature>/      pages and dialogs of one area
docker/                 nginx.conf, and the start script that writes config.json
```

* **Sign-in:** `core/session.ts` wraps `angular-auth-oidc-client` (code flow + PKCE); `core/guards.ts` sends visitors
  to Keycloak and users without the role to "No access".
* **Calls:** the library's interceptor adds the token to calls to `apiUrl` only. `core/errors.ts` shows the problem
  detail of a failed call in a snackbar; a call marked `QUIET` handles its errors itself.
* The `core/` folder is copied between the apps, and shop-manager contains a copy of shop-clerk's screens. Change
  them in every app.

## Container settings

| Variable | Default | Meaning |
|---|---|---|
| `API_URL` | http://localhost:9090 | the gateway, as the browser reaches it |
| `OIDC_ISSUER` | http://localhost:8180/realms/shop | the OpenID provider, as the browser reaches it |
| `OIDC_CLIENT_ID` | the app's name | its Keycloak client |

The gateway must list the app's origin in `GATEWAY_CORS_ALLOWED_ORIGINS`, and the Keycloak client must allow its
URL as redirect URI and web origin.
