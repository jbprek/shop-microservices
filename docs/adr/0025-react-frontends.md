# ADR-0025: React versions of the web frontends

**Status:** Accepted. Runs alongside ADR-0024. Served through the gateway by host name: [ADR-0026](0026-web-apps-through-the-gateway.md).

## Context

The three web apps of ADR-0024 are written in Angular. We also want them in React, to compare the two stacks on the
same screens and backend, and to keep a choice open for the team that takes the frontends over.

## Decision

* **Three React apps in `frontend-react/`, one per role**, with the same screens, rules and behaviour as their
  Angular counterparts:

  | App | Port | Keycloak client | Needs role |
  |---|---|---|---|
  | `shop-web` | 3010 | `shop-web-react` | – / `user` to order |
  | `shop-clerk` | 3011 | `shop-clerk-react` | `clerk` |
  | `shop-manager` | 3012 | `shop-manager-react` | `manager` |

  Like the Angular apps, they are separate projects without a shared library: `src/core/` is copied, and the
  manager app contains a copy of the clerk screens.
* **They run alongside the Angular apps.** Their own ports and Keycloak clients, and the gateway's CORS list holds
  both sets of origins. Compose starts them only with `--profile react`, so the default stack stays as it was.
* **Stack:**

  | Concern | Angular apps | React apps |
  |---|---|---|
  | Language, build | TypeScript, Angular CLI | **JavaScript** (JSX), **Vite**; JSDoc describes the shapes, nothing checks them |
  | Components | Angular Material 3 | **MUI** (Material UI), Material look with a matching theme |
  | Routing | Angular Router, lazy routes | **React Router**, `React.lazy` pages |
  | Server state | signals + `HttpClient` | **TanStack Query** (caching, polling, invalidation after changes) |
  | Sign-in | `angular-auth-oidc-client` | **`oidc-client-ts`** + `react-oidc-context` |
  | Local state | signal store (cart) | `useSyncExternalStore` store (cart), URL search params (filters, paging, selection) |
  | Forms | reactive forms | controlled components with small validation functions |
  | Tests | Vitest + TestBed | **Vitest** + Testing Library (jsdom) |

* **Same contracts as ADR-0024:**
  * Authorization code flow with PKCE; tokens in session storage, renewed with the refresh token.
  * The bearer token goes only to the API URL. The app's fetch wrapper only calls `apiUrl`.
  * A role guard with the services' hierarchy decides what is shown; "No access" for the wrong role.
  * Runtime `config.json` written by the container from `API_URL`, `OIDC_ISSUER` and `OIDC_CLIENT_ID`.
  * nginx images built from a Dockerfile; problem details shown in a snackbar unless the screen handles the error.
* **Plain JavaScript, not TypeScript.** The apps are `.js`/`.jsx`. The API's JSON shapes are JSDoc `@typedef`s in
  `src/core/models.js`, and components, hooks and helpers describe their parameters in JSDoc. These comments are
  documentation and editor hints (`jsconfig.json`); the build does not check them.
* **Errors.** A failed call becomes an `ApiError` carrying the problem detail. The query client shows it, unless
  the query or mutation is marked `meta: { quiet: true }` (the React counterpart of Angular's `QUIET`). Only network
  failures and 5xx are retried, never 4xx.

## Consequences

* Two implementations of the same UI to keep in step: a new screen or rule is built twice, or one version is
  dropped. They share nothing but the API, `config.json` and nginx settings, so either can be removed on its own:
  its folder, its Compose services, its three Keycloak clients and its CORS origins.
* Comparable size: the first bundle is about 625 kB (≈195 kB gzipped) per app, close to the Angular apps.
* Six Keycloak clients and six CORS origins in the dev setup. Each deployed environment lists only the apps it runs.
* **No compile-time type checking.** A wrong field name or argument shows up in a test or at run time, not in the
  build. The lint rule `no-undef` catches misspelled names, the component tests drive every page against a fake API,
  and the smoke test covers the backend. JSDoc can drift from the code; review it with the code it describes.
* **Not covered yet:** as in ADR-0024, no end-to-end browser tests, translations or content security policy.
