#!/bin/bash
# One-shot initialisation of Kafka for the shop (run by the kafka-init service in docker/docker-compose.yml):
#   1. create the topics and the dead-letter topics,
#   2. register the Avro schemas of all integration events in Schema Registry.
# The services start only after this script exited successfully; they neither create topics nor register schemas.
#
# Schemas: platform/shop-event-avro/src/main/avro, mounted at /schemas. Subject = the record's full name
# (RecordNameStrategy), because one topic carries several event types (docs/adr/0017).
# The cp-kafka image has no curl/jq, so the HTTP calls are made with python3's standard library.
set -euo pipefail

BROKER=${BROKER:-kafka:9092}
SCHEMA_REGISTRY_URL=${SCHEMA_REGISTRY_URL:-http://schema-registry:8081}
SCHEMA_DIR=${SCHEMA_DIR:-/schemas}
PARTITIONS=${PARTITIONS:-3}
REPLICATION_FACTOR=${REPLICATION_FACTOR:-1}

# Topics: owner service in the comment. Must match com.example.platform.events.Topics.
TOPICS=(
  shop.catalog.products.v1            # catalog-service
  shop.orders.orders.v1               # orders-service
  shop.inventory.reservations.v1      # inventory-service
)

# Dead-letter topics: <topic>.<consuming service>-dlt, see KafkaConsumerConfiguration.deadLetterTopic in each service.
DLT_TOPICS=(
  shop.catalog.products.v1.orders-service-dlt
  shop.catalog.products.v1.inventory-service-dlt
  shop.inventory.reservations.v1.orders-service-dlt
  shop.orders.orders.v1.inventory-service-dlt
)

# --- Kafka ---------------------------------------------------------------------------------------------------------

echo "Waiting for Kafka broker at $BROKER..."
until kafka-broker-api-versions --bootstrap-server "$BROKER" > /dev/null 2>&1; do
  sleep 2
done
echo "Kafka broker is up."

for topic in "${TOPICS[@]}" "${DLT_TOPICS[@]}"; do
  kafka-topics --bootstrap-server "$BROKER" --create --if-not-exists --topic "$topic" \
    --partitions "$PARTITIONS" --replication-factor "$REPLICATION_FACTOR"
done
echo "Topics:"
kafka-topics --bootstrap-server "$BROKER" --list | grep '^shop\.' | sed 's/^/  /'

# --- Schema Registry -----------------------------------------------------------------------------------------------

# http METHOD URL [BODY]: prints the response body, then the HTTP status code on the last line (000 = no connection)
http() {
  python3 - "$@" <<'PY'
import sys, urllib.request, urllib.error
method, url = sys.argv[1], sys.argv[2]
body = sys.argv[3].encode() if len(sys.argv) > 3 else None
request = urllib.request.Request(url, data=body, method=method,
                                 headers={"Content-Type": "application/vnd.schemaregistry.v1+json"})
try:
    with urllib.request.urlopen(request, timeout=10) as response:
        print(response.read().decode()); print(response.status)
except urllib.error.HTTPError as e:
    print(e.read().decode()); print(e.code)
except Exception as e:
    print(e); print("000")
PY
}

echo "Waiting for Schema Registry at $SCHEMA_REGISTRY_URL..."
until [ "$(http GET "$SCHEMA_REGISTRY_URL/subjects" | tail -n1)" = "200" ]; do
  sleep 2
done
echo "Schema Registry is up."

shopt -s nullglob globstar
SCHEMA_FILES=("$SCHEMA_DIR"/**/*.avsc)
if [ ${#SCHEMA_FILES[@]} -eq 0 ]; then
  echo "No schema files (*.avsc) found under $SCHEMA_DIR! Aborting registration."
  exit 1
fi

# Helper: register one schema with retries and verbose output
register_schema() {
  local schema_file="$1"
  local subject payload

  # Subject = namespace + "." + name; payload = {"schema": "<the file as a JSON string>"}
  subject=$(python3 -c 'import json,sys; s=json.load(open(sys.argv[1])); print(s["namespace"] + "." + s["name"])' "$schema_file")
  payload=$(python3 -c 'import json,sys; print(json.dumps({"schema": open(sys.argv[1]).read()}))' "$schema_file")

  echo "Registering schema file '$schema_file' for subject '$subject'"

  local attempts=0 max_attempts=5 resp http_code body
  while [ $attempts -lt $max_attempts ]; do
    attempts=$((attempts+1))

    # normalize=true: the services look schemas up normalized too (normalize.schemas in application.yml)
    resp=$(http POST "$SCHEMA_REGISTRY_URL/subjects/$subject/versions?normalize=true" "$payload")
    http_code=$(echo "$resp" | tail -n1)
    body=$(echo "$resp" | sed '$d')

    echo "  attempt $attempts: HTTP $http_code $body"

    if [ "$http_code" -ge 200 ] && [ "$http_code" -lt 300 ]; then
      return 0
    fi
    if [ "$http_code" = "409" ]; then
      echo "  incompatible with the registered versions of $subject: not retried"
      return 1
    fi

    sleep 2
  done

  echo "Failed to register schema for subject $subject after $max_attempts attempts."
  return 1
}

for schema_file in "${SCHEMA_FILES[@]}"; do
  register_schema "$schema_file" || exit 1
done

echo "Subjects:"
http GET "$SCHEMA_REGISTRY_URL/subjects" | sed '$d'

echo "Done."
