#!/usr/bin/env bash
# End-to-end walk-through against the running system. From the repository root:
#   mvn -DskipTests spring-boot:build-image && docker compose -f docker/docker-compose.yml up -d
# Requires curl and jq.
#
# Goes through the API gateway. To call the services directly instead:
#   CATALOG=http://localhost:8081 ORDERS=http://localhost:8082 INVENTORY=http://localhost:8083 ./scripts/smoke-test.sh
#
# Signs in as the dev users of Keycloak's shop realm (docs/adr/0023): clara (clerk) maintains catalog and stock, alice
# (customer) orders, bob (another customer) must not see alice's orders, mike (manager) sees and completes them.
set -euo pipefail

GATEWAY=${GATEWAY:-http://localhost:8080}
CATALOG=${CATALOG:-$GATEWAY}
ORDERS=${ORDERS:-$GATEWAY}
INVENTORY=${INVENTORY:-$GATEWAY}
TOKEN_URL=${TOKEN_URL:-http://localhost:8180/realms/shop/protocol/openid-connect/token}

step() { printf '\n\033[1m▶ %s\033[0m\n' "$*"; }

# token <user>: an access token of a dev user (password = user name) through the shop-cli client
token() {
  curl -sf -d grant_type=password -d client_id=shop-cli -d "username=$1" -d "password=$1" "$TOKEN_URL" \
    | jq -r .access_token
}

# status <curl args...>: only the HTTP status
status() { curl -s -o /dev/null -w '%{http_code}' "$@"; }

# expect <status> <description> <curl args...>
expect() {
  local want=$1 what=$2; shift 2
  local got
  got=$(status "$@")
  if [[ $got != "$want" ]]; then echo "✘ $what: expected HTTP $want, got $got" >&2; exit 1; fi
  echo "✔ $what → $got"
}

# wait_for <description> <command that succeeds when ready>
wait_for() {
  local what=$1; shift
  for _ in $(seq 1 120); do
    if eval "$@" > /dev/null 2>&1; then return 0; fi
    sleep 1
  done
  echo "Timed out waiting for: $what" >&2
  exit 1
}

# routable <url>: the request reached a service. Through the gateway, 503 means the service is not (yet) registered
# in Eureka or not yet in the gateway's copy of the registry. Signed in as sam (superuser), since the gateway answers
# 401 to anonymous calls without asking a service.
routable() {
  local code
  code=$(status -H "Authorization: Bearer $SAM" "$1")
  [[ $code != 000 && $code != 401 && $code != 502 && $code != 503 ]]
}

step "Signing in (Keycloak at ${TOKEN_URL%%/realms/*})"
wait_for "keycloak" "token sam | grep -qv null"
SAM=$(token sam); CLARA=$(token clara); ALICE=$(token alice); BOB=$(token bob); MIKE=$(token mike)
echo "clara (clerk), alice and bob (customers), mike (manager), sam (superuser)"
CLERK=(-H "Authorization: Bearer $CLARA")
CUSTOMER=(-H "Authorization: Bearer $ALICE")
OTHER_CUSTOMER=(-H "Authorization: Bearer $BOB")
MANAGER=(-H "Authorization: Bearer $MIKE")

step "Waiting for services (via the gateway: until each is registered in Eureka)"
wait_for "catalog" "routable $CATALOG/api/products?size=1"
wait_for "orders" "routable $ORDERS/api/orders/00000000-0000-0000-0000-000000000000"
wait_for "inventory" "routable $INVENTORY/api/inventory"
echo "X-Request-Id: $(curl -s -D - -o /dev/null "$CATALOG/api/products?size=1" | tr -d '\r' \
  | sed -n 's/^[Xx]-[Rr]equest-[Ii]d: //p')"


RUN=$(date +%s)
SKU="MUG-$RUN"

# create_category <name> [parentId]: prints the new category's id. Names carry the run id: siblings must be unique.
create_category() {
  local parent=${2:+\"$2\"}
  curl -sf -X POST "$CATALOG/api/categories" "${CLERK[@]}" -H 'Content-Type: application/json' \
    -d "{\"name\":\"$1 $RUN\",\"parentId\":${parent:-null}}" | jq -r .id
}

step "Catalog: create category path Home > Kitchen > Mugs"
HOME_ID=$(create_category "Home")
KITCHEN_ID=$(create_category "Kitchen" "$HOME_ID")
MUGS_ID=$(create_category "Mugs" "$KITCHEN_ID")
curl -sf "$CATALOG/api/categories/$MUGS_ID" | jq -r .pathName

step "Catalog: register product $SKU in the leaf category Mugs"
PRODUCT_ID=$(curl -sf -X POST "$CATALOG/api/products" "${CLERK[@]}" -H 'Content-Type: application/json' \
  -d "{\"sku\":\"$SKU\",\"name\":\"Coffee mug\",\"price\":4.50,\"currency\":\"EUR\",\"categoryId\":\"$MUGS_ID\",
       \"imageUrl\":\"https://cdn.example.com/img/mug.jpg\",\"description\":\"Stoneware mug, 350 ml\"}" | jq -r .id)
echo "productId=$PRODUCT_ID"

step "Catalog: list products under Home (includes all categories below it)"
curl -sf "$CATALOG/api/products?categoryId=$HOME_ID&size=10" | jq -r '.content[] | "\(.sku)  \(.categoryPathName)"'

step "Inventory: wait until ProductRegistered arrived, then receive 5 units"
wait_for "inventory tracks product" "curl -sf -H 'Authorization: Bearer $CLARA' $INVENTORY/api/inventory/$PRODUCT_ID"
curl -sf -X POST "$INVENTORY/api/inventory/$PRODUCT_ID/receipts" "${CLERK[@]}" -H 'Content-Type: application/json' \
  -d '{"quantity":5}' | jq .

# place_order <quantity>: as alice; the order is hers because her token says so
place_order() {
  curl -s -X POST "$ORDERS/api/orders" "${CUSTOMER[@]}" -H 'Content-Type: application/json' \
    -d "{\"items\":[{\"productId\":\"$PRODUCT_ID\",\"quantity\":$1}]}"
}

# order <id> [jq filter]: alice reads her order
order() { curl -sf "${CUSTOMER[@]}" "$ORDERS/api/orders/$1" | jq "${2:-.}"; }

step "Orders: alice places an order for 3 (retries until orders' product replica has received ProductRegistered)"
ORDER_1=""
for _ in $(seq 1 60); do
  RESPONSE=$(place_order 3)
  if jq -e '.status == "PLACED"' <<< "$RESPONSE" > /dev/null 2>&1; then
    ORDER_1=$(jq -r .id <<< "$RESPONSE")
    break
  fi
  sleep 1
done
[ -n "$ORDER_1" ] || { echo "Orders never learned about product $PRODUCT_ID" >&2; exit 1; }
echo "orderId=$ORDER_1"

step "Saga: order 1 becomes CONFIRMED once inventory reserved stock"
wait_for "order confirmed" "order $ORDER_1 | jq -e '.status == \"CONFIRMED\" or .status == \"REJECTED\"'"
order "$ORDER_1" '{id, customerId, status, total, closingReason}'

step "Saga: an order exceeding available stock is REJECTED"
ORDER_2=$(place_order 4 | jq -r .id)
wait_for "order rejected" "order $ORDER_2 | jq -e '.status == \"REJECTED\"'"
order "$ORDER_2" '{id, status, closingReason}'

step "Inventory: current stock"
curl -sf "${CLERK[@]}" "$INVENTORY/api/inventory/$PRODUCT_ID" | jq .

step "Orders: alice cancels order 1 → inventory releases its reservation"
curl -sf -X POST "$ORDERS/api/orders/$ORDER_1/cancel" "${CUSTOMER[@]}" -H 'Content-Type: application/json' \
  -d '{"reason":"Changed my mind"}' | jq '{id, status}'
sleep 2
curl -sf "${CLERK[@]}" "$INVENTORY/api/inventory/$PRODUCT_ID" | jq .

step "Orders: alice orders 1 more; mike (manager) finds it among her orders and completes it"
ORDER_3=$(place_order 1 | jq -r .id)
wait_for "order 3 confirmed" "order $ORDER_3 | jq -e '.status == \"CONFIRMED\"'"
ALICE_ID=$(order "$ORDER_3" | jq -r .customerId)   # her token's subject
curl -sf "${MANAGER[@]}" "$ORDERS/api/orders?customerId=$ALICE_ID" | jq -r '.[] | "\(.id)  \(.status)"'
curl -sf -X POST "${MANAGER[@]}" "$ORDERS/api/orders/$ORDER_3/complete" | jq '{id, status}'

step "Catalog: clara changes the price → new orders use it (existing orders keep their captured price)"
curl -sf -X PUT "$CATALOG/api/products/$PRODUCT_ID/price" "${CLERK[@]}" -H 'Content-Type: application/json' \
  -d '{"price":5.20,"currency":"EUR"}' | jq '{id, price}'

step "Security: who may do what"
expect 200 "anonymous browses the catalog" "$CATALOG/api/products?size=1"
expect 401 "anonymous registers a product" -X POST "$CATALOG/api/products" -H 'Content-Type: application/json' -d '{}'
expect 401 "forged token" -H 'Authorization: Bearer forged' "$ORDERS/api/orders/$ORDER_1"
expect 403 "alice (customer) registers a product" -X POST "${CUSTOMER[@]}" "$CATALOG/api/products" \
  -H 'Content-Type: application/json' -d '{}'
expect 403 "clara (clerk) reads an order" "${CLERK[@]}" "$ORDERS/api/orders/$ORDER_1"
expect 403 "mike (manager) imports" -X POST "${MANAGER[@]}" "$CATALOG/api/imports/categories" \
  -H 'Content-Type: text/csv' --data-binary $'path\n'
expect 404 "bob reads alice's order" "${OTHER_CUSTOMER[@]}" "$ORDERS/api/orders/$ORDER_1"
expect 200 "mike (manager) reads alice's order" "${MANAGER[@]}" "$ORDERS/api/orders/$ORDER_1"

printf '\n\033[1;32m✔ Smoke test passed\033[0m\n'
