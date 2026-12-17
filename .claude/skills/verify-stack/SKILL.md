---
name: verify-stack
description: End-to-end check of shop-microservices on Docker. Use it after changing services, the gateway, the Keycloak realm, Compose or the web apps, before reporting the work as done.
---

# Verify the stack on Docker

Run from the repository root. Keep temporary files in the session's tmp dir, not in `/tmp` or the repo.

## 1. Build what changed

- Services, gateway, Eureka: `mvn -B -q -DskipTests -pl <module> -am spring-boot:build-image`, or without `-pl`
  for all of them.
  - Buildpack images always show a creation date in 1980. Check the running container's behaviour instead.
- Web apps are built by Compose with `--build` in step 3.

## 2. Make sure nothing is running

```bash
docker compose -f docker/docker-compose.yml ps -a
```

If it lists containers, **stop and ask the user**: they may be theirs. Only stop or remove what you started.

## 3. Start and wait for the gateway

```bash
docker compose -f docker/docker-compose.yml up -d --build
for i in $(seq 1 60); do
  [ "$(curl -s -o /dev/null -w '%{http_code}' 'http://localhost:9090/api/products?size=1')" = 200 ] && break
  sleep 5
done
```

A new volume (`down -v` last time) imports `docker/keycloak/shop-realm.json` again. Realm changes need that, or
`up -d --force-recreate keycloak`.

## 4. Web apps

For `3000:shop`, `3001:clerk` and `3002:manager`, check that:
- `http://localhost:<port>/` and `http://<host>.localhost:9090/` answer 200 with `id="root"`;
- `config.json` has the expected `clientId` and `apiUrl`;
- a hashed asset is sent with `Cache-Control: … immutable`.

## 5. Logins per role (PKCE, like a browser)

```bash
L=.claude/skills/verify-stack/login.sh
A=$($L shop-web 3000 alice 2>/dev/null)
C=$($L shop-clerk 3001 clara 2>/dev/null)
M=$(REDIRECT=http://manager.localhost:9090/ $L shop-manager 0 mike 2>/dev/null)
```

- Decode a token's payload to check `azp` and `preferred_username`.
- **Always quote tokens** (`"$C"`). Discard stderr when you capture them: a stray word in the variable shifts the
  arguments, and the gateway then answers "Invalid CORS request".

## 6. Order flow through the gateway

Send `Origin` the way the app would.
1. The clerk creates a category and a product, then receives stock (`POST /api/inventory/{id}/receipts`). Retry for
   a few seconds: the stock row appears by event.
2. Alice places an order. Poll it until it leaves `PLACED`: it should become `CONFIRMED`.
3. Mike finds it with `GET /api/orders/search?status=CONFIRMED&customer=ali` and completes it
   (`POST /api/orders/{id}/complete`), which returns `COMPLETED`.

Add the checks for what the change is about: CORS preflight for a new origin, `401`/`403` for a new rule, `503`
when a dependency is stopped, and so on.

## 7. Smoke test and clean up

```bash
dir=${CLAUDE_JOB_DIR:+$CLAUDE_JOB_DIR/tmp}; dir=${dir:-$HOME/.cache/shop-verify}; mkdir -p "$dir"
log=$(mktemp -p "$dir")
./scripts/smoke-test.sh > "$log" 2>&1; echo "exit $?"; tail -1 "$log"
docker compose -f docker/docker-compose.yml down -v
docker compose -f docker/docker-compose.yml ps -a     # empty again
```

Remove images you made obsolete, e.g. after a rename.

## 8. Report

List each check and its result. Say plainly what failed or was skipped. Tell the user what they must do themselves:
rebuild images, recreate the Keycloak volume, re-import data.
