---
name: frontend-change
description: Change the React web apps in frontend/ (shop-web for customers, shop-clerk, shop-manager). Use it for any screen, API call, sign-in, styling or build change there, and when adding a web app origin, port or Keycloak client.
---

# Changing the web apps

Read [frontend/README.md](../../../frontend/README.md) and [ADR-0024](../../../docs/adr/0024-web-frontends.md) first.

## Copies: change every one

The three apps are separate projects without a shared library:
- `src/core/` (config, auth, session, http, api, errors, notifications, theme, models) exists in **all three**;
- shop-manager contains a **copy of the clerk screens** (`products/`, `categories/`, `stock/`).

Find every copy before editing, and apply the same change to each:

```bash
grep -rln "<symbol>" frontend/*/src
diff -r frontend/shop-clerk/src/products frontend/shop-manager/src/products
```

## Rules

- **Plain JavaScript**, not TypeScript:
  - API shapes are JSDoc `@typedef`s in `src/core/models.js`;
  - components, hooks and helpers document their parameters with `@param`;
  - nothing type-checks the code, so the tests have to.
- **API calls:**
  - only through `core/http.js` and the hooks in `core/api.js` (TanStack Query);
  - errors appear as a snackbar automatically; pass `meta: { quiet: true }` when the screen shows the error itself.
- **State:** filters, page and selection live in URL search params; the cart is a `useSyncExternalStore` store.
- **Roles:** route guards (`RequireRole`) only shape the UI. The gateway and the services enforce access.
- **Tests:**
  - every page is tested against a fake API: `renderRoutes` / `renderAt` and `fakeHttp` from `src/test/render.jsx`;
  - the session is mocked with `vi.mock('../core/session')`;
  - query elements by role and accessible name.

## Build each app you touched

```bash
source ~/.nvm/nvm.sh
cd frontend/<app>
npm run lint && npx vitest run && npm run build && npx prettier --check src vite.config.js
```

To format: `npm run format`. Use `npm ci` after a dependency change, and commit the updated `package-lock.json`.

## New origin, port or Keycloak client

All of these must agree:
1. `docker/keycloak/shop-realm.json`: the client's `redirectUris`, `webOrigins` and
   `post.logout.redirect.uris` (several separated by `##`).
2. The gateway's `GATEWAY_CORS_ALLOWED_ORIGINS`, and `GATEWAY_FRONTENDS` when it is served by host name. Set both
   in `docker/docker-compose.yml` and in `infrastructure/api-gateway/src/main/resources/application-dev.yml`.
3. The app's `vite.config.js` port (`strictPort`), `public/config.json`, the Dockerfile `ENV`, and the Compose
   service.
4. Docs: README tables, `frontend/README.md`, `docs/configuration.md`.

Then run the `verify-stack` skill: it logs in through Keycloak for real and recreates the realm from the file.
