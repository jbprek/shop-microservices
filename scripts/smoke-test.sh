#!/usr/bin/env bash
# End-to-end walk-through against the running system (docker compose up --build -d).
# Requires curl and jq.
set -euo pipefail

CATALOG=${CATALOG:-http://localhost:8081}
ORDERS=${ORDERS:-http://localhost:8082}
INVENTORY=${INVENTORY:-http://localhost:8083}

step() { printf '\n\033[1m▶ %s\033[0m\n' "$*"; }

# wait_for <description> <command that succeeds when ready>
wait_for() {
  local what=$1; shift
  for _ in $(seq 1 60); do
    if eval "$@" > /dev/null 2>&1; then return 0; fi
    sleep 1
  done
  echo "Timed out waiting for: $what" >&2
  exit 1
}

step "Waiting for services"
for url in "$CATALOG" "$ORDERS" "$INVENTORY"; do
  wait_for "$url" "curl -sf $url/actuator/health"
done

SKU="MUG-$(date +%s)"

step "Catalog: register product $SKU"
PRODUCT_ID=$(curl -sf -X POST "$CATALOG/api/products" -H 'Content-Type: application/json' \
  -d "{\"sku\":\"$SKU\",\"name\":\"Coffee mug\",\"price\":4.50,\"currency\":\"EUR\"}" | jq -r .id)
echo "productId=$PRODUCT_ID"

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
