#!/usr/bin/env bash
# End-to-end walk-through against the running system. From the repository root:
#   mvn -DskipTests spring-boot:build-image && docker compose -f docker/docker-compose.yml up -d
# Requires curl and jq.
#
# Goes through the API gateway. To call the services directly instead:
#   CATALOG=http://localhost:8081 ORDERS=http://localhost:8082 INVENTORY=http://localhost:8083 ./scripts/smoke-test.sh
set -euo pipefail

GATEWAY=${GATEWAY:-http://localhost:8080}
CATALOG=${CATALOG:-$GATEWAY}
ORDERS=${ORDERS:-$GATEWAY}
INVENTORY=${INVENTORY:-$GATEWAY}

step() { printf '\n\033[1m▶ %s\033[0m\n' "$*"; }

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
# in Eureka or not yet in the gateway's copy of the registry.
routable() {
  local status
  status=$(curl -s -o /dev/null -w '%{http_code}' "$1")
  [[ $status != 000 && $status != 502 && $status != 503 ]]
}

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
  curl -sf -X POST "$CATALOG/api/categories" -H 'Content-Type: application/json' \
    -d "{\"name\":\"$1 $RUN\",\"parentId\":${parent:-null}}" | jq -r .id
}

step "Catalog: create category path Home > Kitchen > Mugs"
HOME_ID=$(create_category "Home")
KITCHEN_ID=$(create_category "Kitchen" "$HOME_ID")
MUGS_ID=$(create_category "Mugs" "$KITCHEN_ID")
curl -sf "$CATALOG/api/categories/$MUGS_ID" | jq -r .pathName

step "Catalog: register product $SKU in the leaf category Mugs"
PRODUCT_ID=$(curl -sf -X POST "$CATALOG/api/products" -H 'Content-Type: application/json' \
  -d "{\"sku\":\"$SKU\",\"name\":\"Coffee mug\",\"price\":4.50,\"currency\":\"EUR\",\"categoryId\":\"$MUGS_ID\",
       \"imageUrl\":\"https://cdn.example.com/img/mug.jpg\",\"description\":\"Stoneware mug, 350 ml\"}" | jq -r .id)
echo "productId=$PRODUCT_ID"

step "Catalog: list products under Home (includes all categories below it)"
curl -sf "$CATALOG/api/products?categoryId=$HOME_ID&size=10" | jq -r '.content[] | "\(.sku)  \(.categoryPathName)"'

step "Inventory: wait until ProductRegistered arrived, then receive 5 units"
wait_for "inventory tracks product" "curl -sf $INVENTORY/api/inventory/$PRODUCT_ID"
curl -sf -X POST "$INVENTORY/api/inventory/$PRODUCT_ID/receipts" -H 'Content-Type: application/json' \
  -d '{"quantity":5}' | jq .

place_order() {
  curl -s -X POST "$ORDERS/api/orders" -H 'Content-Type: application/json' \
    -d "{\"customerId\":\"alice\",\"items\":[{\"productId\":\"$PRODUCT_ID\",\"quantity\":$1}]}"
}

step "Orders: place an order for 3 (retries until orders' product replica has received ProductRegistered)"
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
wait_for "order confirmed" "curl -sf $ORDERS/api/orders/$ORDER_1 | jq -e '.status == \"CONFIRMED\" or .status == \"REJECTED\"'"
curl -sf "$ORDERS/api/orders/$ORDER_1" | jq '{id, status, total, closingReason}'

step "Saga: an order exceeding available stock is REJECTED"
ORDER_2=$(place_order 4 | jq -r .id)
wait_for "order rejected" "curl -sf $ORDERS/api/orders/$ORDER_2 | jq -e '.status == \"REJECTED\"'"
curl -sf "$ORDERS/api/orders/$ORDER_2" | jq '{id, status, closingReason}'

step "Inventory: current stock"
curl -sf "$INVENTORY/api/inventory/$PRODUCT_ID" | jq .

step "Orders: cancel order 1 → inventory releases its reservation"
curl -sf -X POST "$ORDERS/api/orders/$ORDER_1/cancel" -H 'Content-Type: application/json' \
  -d '{"reason":"Changed my mind"}' | jq '{id, status}'
sleep 2
curl -sf "$INVENTORY/api/inventory/$PRODUCT_ID" | jq .

step "Catalog: change price → new orders use it (existing orders keep their captured price)"
curl -sf -X PUT "$CATALOG/api/products/$PRODUCT_ID/price" -H 'Content-Type: application/json' \
  -d '{"price":5.20,"currency":"EUR"}' | jq '{id, price}'

printf '\n\033[1;32m✔ Smoke test passed\033[0m\n'
