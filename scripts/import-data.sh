#!/bin/sh
# Imports CSV files in two steps (docs/adr/0019):
#   1. catalog-service: categories*.csv, then products*.csv
#   2. inventory-service: stock*.csv, repeated while rows are pending, i.e. until inventory has received the
#      ProductRegistered events of step 1
# Every import is an idempotent upsert: running this again with the same files changes nothing.
#
#   ./scripts/import-data.sh [directory]        # default: docker/import
#
# Run by the one-shot data-import service in docker/docker-compose.yml on startup; run it from the host for later
# batch updates. Needs only sh and curl. Exits non-zero if a row failed or stock rows were still pending at the end.
#
# Environment: CATALOG_URL (default http://localhost:8081), INVENTORY_URL (http://localhost:8083),
#              TOKEN_URL (http://localhost:8180/realms/shop/protocol/openid-connect/token), IMPORT_CLIENT_ID
#              (shop-import) and IMPORT_CLIENT_SECRET (or the file /run/secrets/IMPORT_CLIENT_SECRET): imports need
#              a superuser's token (docs/adr/0023), obtained with these client credentials,
#              STOCK_ATTEMPTS (30) and STOCK_DELAY (2 seconds) for step 2,
#              IMPORT_ONLY_IF_EMPTY (false): if true, do nothing when the catalog already has products. Set by
#              docker-compose, so the sample data seeds a new system but never overwrites later changes.

set -eu

DIR=${1:-docker/import}
CATALOG_URL=${CATALOG_URL:-http://localhost:8081}
INVENTORY_URL=${INVENTORY_URL:-http://localhost:8083}
STOCK_ATTEMPTS=${STOCK_ATTEMPTS:-30}
STOCK_DELAY=${STOCK_DELAY:-2}
IMPORT_ONLY_IF_EMPTY=${IMPORT_ONLY_IF_EMPTY:-false}
TOKEN_URL=${TOKEN_URL:-http://localhost:8180/realms/shop/protocol/openid-connect/token}
IMPORT_CLIENT_ID=${IMPORT_CLIENT_ID:-shop-import}
if [ -z "${IMPORT_CLIENT_SECRET:-}" ] && [ -f /run/secrets/IMPORT_CLIENT_SECRET ]; then
  IMPORT_CLIENT_SECRET=$(cat /run/secrets/IMPORT_CLIENT_SECRET)
fi
IMPORT_CLIENT_SECRET=${IMPORT_CLIENT_SECRET:-import-dev-secret}   # the dev realm's secret

STATUS=0

log() { echo "[import] $*"; }

wait_for() { # <name> <base url>
  i=0
  until curl -sf "$2/actuator/health" > /dev/null 2>&1; do
    i=$((i + 1))
    if [ "$i" -ge 60 ]; then log "ERROR: $1 not reachable at $2"; exit 1; fi
    log "Waiting for $1 ..."
    sleep 2
  done
}

# field <json> <name>: a number from the (flat) report
field() { echo "$1" | sed -n "s/.*\"$2\":\([0-9]*\).*/\1/p"; }

# token: prints a fresh access token of the import client (client credentials); fails if Keycloak refuses.
# Runs in a subshell ($(token)), so errors go to stderr and the caller checks the exit status.
token() {
  response=$(curl -sS -w '\n%{http_code}' -d grant_type=client_credentials -d "client_id=$IMPORT_CLIENT_ID" \
    --data-urlencode "client_secret=$IMPORT_CLIENT_SECRET" "$TOKEN_URL") || { log "ERROR: no token from $TOKEN_URL" >&2; return 1; }
  if [ "$(echo "$response" | tail -n 1)" != "200" ]; then
    log "ERROR: no token from $TOKEN_URL: $(echo "$response" | sed '$d')" >&2
    return 1
  fi
  echo "$response" | sed '$d' | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p'
}

# post <url> <file>: sets BODY; fails the script on an HTTP error (unreadable file, service down, no permission).
# A token per request: the stock step may retry for longer than a token lives.
post() {
  bearer=$(token) || exit 1
  response=$(curl -sS -w '\n%{http_code}' -H "Authorization: Bearer $bearer" -H 'Content-Type: text/csv' \
    --data-binary "@$2" "$1")
  code=$(echo "$response" | tail -n 1)
  BODY=$(echo "$response" | sed '$d')
  if [ "$code" != "200" ]; then
    log "ERROR: $2 → HTTP $code: $BODY"
    exit 1
  fi
}

# report <file>: prints the counts and the issues of BODY; remembers failed rows for the exit status
report() {
  log "$1: rows=$(field "$BODY" rows) applied=$(field "$BODY" applied) unchanged=$(field "$BODY" unchanged)" \
      "failed=$(field "$BODY" failed)${2:+ pending=$(field "$BODY" pending)}"
  case "$BODY" in
    *'"issues":[]'*) ;;
    *) log "  issues: $(echo "$BODY" | sed -n 's/.*"issues":\(\[.*\]\).*/\1/p')" ;;
  esac
  if [ "$(field "$BODY" failed)" != "0" ]; then STATUS=1; fi
}

files() { # <prefix>: the matching files, sorted
  for f in "$DIR"/"$1"*.csv; do [ -f "$f" ] && echo "$f"; done | sort
}

[ -d "$DIR" ] || { log "ERROR: no such directory: $DIR"; exit 1; }

# --- Step 1: catalog -------------------------------------------------------------------------------------------------
wait_for catalog-service "$CATALOG_URL"

if [ "$IMPORT_ONLY_IF_EMPTY" = "true" ]; then
  total=$(curl -sf "$CATALOG_URL/api/products?size=1" | sed -n 's/.*"totalElements":\([0-9]*\).*/\1/p')
  if [ "${total:-0}" != "0" ]; then
    log "Catalog already has $total product(s); nothing imported (IMPORT_ONLY_IF_EMPTY=true)"
    exit 0
  fi
fi

for f in $(files categories); do post "$CATALOG_URL/api/imports/categories" "$f"; report "$f"; done
for f in $(files products); do post "$CATALOG_URL/api/imports/products" "$f"; report "$f"; done

# --- Step 2: stock, after the catalog ------------------------------------------------------------------------------
wait_for inventory-service "$INVENTORY_URL"

for f in $(files stock); do
  attempt=1
  while :; do
    post "$INVENTORY_URL/api/imports/stock" "$f"
    pending=$(field "$BODY" pending)
    if [ "$pending" = "0" ] || [ "$attempt" -ge "$STOCK_ATTEMPTS" ]; then break; fi
    log "$f: $pending row(s) pending until inventory has seen the products; retrying in ${STOCK_DELAY}s"
    attempt=$((attempt + 1))
    sleep "$STOCK_DELAY"
  done
  report "$f" pending
  if [ "$pending" != "0" ]; then log "ERROR: $f: $pending row(s) still pending"; STATUS=1; fi
done

log "Done"
exit "$STATUS"
