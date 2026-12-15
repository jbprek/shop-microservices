# Messaging

## Topics

| Topic | Owner (only writer) | Key | Events | Readers |
|---|---|---|---|---|
| `shop.catalog.products.v1` | catalog-service | productId | `ProductRegistered`, `ProductPriceChanged`, `ProductDiscontinued` | orders, inventory |
| `shop.orders.orders.v1` | orders-service | orderId | `OrderPlaced`, `OrderConfirmed`, `OrderRejected`, `OrderCancelled`, `OrderCompleted` | inventory |
| `shop.inventory.reservations.v1` | inventory-service | orderId | `StockReserved`, `StockReservationFailed` | orders |
| `<topic>.<service>-dlt` | the consuming service | as source | records that failed 4 retries, or failed permanently at once | operators |

Names are constants in `com.example.platform.events.Topics`. All topics, the dead-letter topics included, are created
at startup by the one-shot `kafka-init` container ([`docker/kafka/kafka-init.sh`](../docker/kafka/kafka-init.sh): 3
partitions, replication factor 1, both configurable via its environment). The services start only after it succeeded
and create no topics themselves; broker auto-creation is disabled. Integration tests get their topics from
`@EmbeddedKafka(topics = …)`.

## Event catalogue

All events implement `IntegrationEvent` (`eventId`, `occurredAt`, `partitionKey()`) and live in
`platform/shop-event-contracts` as Java records: that is what the services' code uses. On the wire they are
**Avro**, one schema per event type in `platform/shop-event-avro/src/main/avro` ([ADR-0017](adr/0017-avro-schema-registry.md)).

| Event | Fields | Consumer reaction |
|---|---|---|
| `ProductRegistered` | productId, sku, name, price, currency (no category, image or description: catalog-only, [ADR-0013](adr/0013-category-tree.md)) | orders: create replica · inventory: start tracking |
| `ProductPriceChanged` | productId, price, currency | orders: update replica price |
| `ProductDiscontinued` | productId | orders: replica not orderable |
| `OrderPlaced` | orderId, customerId, items[productId, quantity], total, currency | inventory: reserve all or nothing, reply |
| `OrderConfirmed` | orderId | – |
| `OrderRejected` | orderId, reason | – |
| `OrderCancelled` | orderId, items, reason | inventory: release reservation |
| `OrderCompleted` | orderId | – |
| `StockReserved` | orderId | orders: `PLACED → CONFIRMED` |
| `StockReservationFailed` | orderId, shortages[productId, requested, available] | orders: `PLACED → REJECTED` |

## Wire format: Avro + Schema Registry

* **Schemas:** `platform/shop-event-avro/src/main/avro/<context>/<Event>.avsc`, namespace
  `com.example.platform.events.avro.<context>`. Logical types: `uuid` (ids), `timestamp-micros` (`occurredAt`),
  `decimal(19,4)` (amounts); optional texts are `["null","string"]`. `avro-maven-plugin` generates classes from them.
* **Subjects:** one per event type, named after the record (`RecordNameStrategy`), e.g.
  `com.example.platform.events.avro.orders.OrderPlaced`. A topic carries several event types, so the default
  one-subject-per-topic naming does not fit. Dead-letter topics reuse the same subjects.
* **Registration:** `kafka-init.sh` registers every `.avsc` file at startup. The services run with
  `auto.register.schemas: false`: an event without a registered schema fails to send instead of publishing an
  unreviewed contract. Integration tests use an in-memory registry (`mock://shop-<service>`) with auto-registration.
* **Serializer:** `IntegrationEventAvroSerializer` maps the contract record to the generated class
  (`AvroEventMapper`) and writes it with Confluent's `KafkaAvroSerializer` (magic byte + schema id + Avro binary).
  `byte[]` values pass through unchanged, so dead-lettered undeserializable records keep their original bytes.
* **Deserializer:** `IntegrationEventAvroDeserializer` reads with the writer's schema from the registry into the
  generated class and maps it back to the contract record, so listeners keep dispatching on record types. An event
  type the mapper does not know stays an Avro record and lands in the listener's `isDefault` handler.
* Any Avro client can read the topics, e.g. `kafka-avro-console-consumer` in the `schema-registry` container, or
  **kowl** on http://localhost:8090.

Excerpt of `orders/OrderPlaced.avsc`:

```json
{
  "type": "record", "name": "OrderPlaced", "namespace": "com.example.platform.events.avro.orders",
  "fields": [
    { "name": "eventId",    "type": { "type": "string", "logicalType": "uuid" } },
    { "name": "occurredAt", "type": { "type": "long", "logicalType": "timestamp-micros" } },
    { "name": "orderId",    "type": { "type": "string", "logicalType": "uuid" } },
    { "name": "customerId", "type": "string" },
    { "name": "items", "type": { "type": "array", "items": { "type": "record", "name": "OrderPlacedItem",
        "fields": [ { "name": "productId", "type": { "type": "string", "logicalType": "uuid" } },
                    { "name": "quantity", "type": "int" } ] } } },
    { "name": "total",      "type": { "type": "bytes", "logicalType": "decimal", "precision": 19, "scale": 4 } },
    { "name": "currency",   "type": "string" }
  ]
}
```

## Publishing: outbox → Kafka

```java
// application service, inside @Transactional
orders.save(order);
order.pullDomainEvents().forEach(events::publishEvent);   // Spring ApplicationEventPublisher
```

1. Spring Modulith's **Event Publication Registry** (`spring-modulith-starter-jpa`) writes one row per event into
   `event_publication` in the same transaction as the aggregate.
2. After commit, `spring-modulith-events-kafka` sends the event. Which events and where to is configured in
   `adapter/out/messaging/KafkaEventPublicationConfiguration`:
   ```java
   EventExternalizationConfiguration.externalizing()
       .selectByType(IntegrationEvent.class)
       .routeAll(e -> RoutingTarget.forTarget(Topics.ORDERS).andKey(((IntegrationEvent) e).partitionKey()))
       .build();
   ```
   (Selection by type, because the event classes live in a library outside the application package, where the
   default `@Externalized` lookup does not apply.)
3. The row is marked completed once Kafka acknowledged (`acks=all`, idempotent producer). If sending fails (the
   producer gives up after `delivery.timeout.ms` = 30 s), the row is marked failed. `OutboxResubmission`
   (`adapter/out/messaging`) resubmits failed rows older than 1 minute every minute, and on restart they are
   resubmitted too. Rows stuck in progress, e.g. because the instance died mid-send, are marked failed after 5 minutes
   (`spring.modulith.events.staleness.*`) and then resubmitted the same way ([ADR-0016](adr/0016-resilience.md)).

Spring Modulith 2.1 can also hand externalization to Namastack Outbox or JobRunr for scheduled retries and
stronger delivery guarantees – a drop-in upgrade if the restart-based resubmission is not enough.

## Consuming: listener → inbox → use case

```java
@KafkaListener(id = "inventory-order-events", groupId = "inventory-service", topics = Topics.ORDERS)
class OrderEventsListener {

    @KafkaHandler @Transactional
    public void on(OrderPlaced event) {
        if (inbox.firstDelivery(event)) {          // inbox row in the same transaction
            inventory.reserve(event.orderId(), …); // primary port
        }
    }

    @KafkaHandler(isDefault = true)
    public void ignore(Object event) { }           // tolerant reader
}
```

* **Deserialization:** `ErrorHandlingDeserializer` → `IntegrationEventAvroDeserializer` (Avro → contract record).
  `@KafkaHandler` dispatches by record type. Undeserializable records go to the dead-letter topic.
* **Idempotency (inbox):** `IdempotentConsumer` inserts the `eventId` into `inbox_processed_events` and skips known
  ids. Because it shares the transaction with the use case, either both commit or neither does.
* **Errors:** `DefaultErrorHandler` retries up to 4× with exponential backoff (1 s, 2 s, 4 s, 8 s), each time in a
  new transaction, then `DeadLetterPublishingRecoverer` writes to `<topic>.<service>-dlt` (per consuming service, so
  orders' and inventory's dead letters never mix). Failures a retry cannot fix (`DomainException`,
  `ResourceNotFoundException`, `IllegalArgumentException`, deserialization errors) are dead-lettered at once
  ([ADR-0016](adr/0016-resilience.md)).
* **Ordering:** one partition is processed sequentially; keys keep each aggregate's events in one partition.

## Contract evolution rules

| Change | Allowed? | How |
|---|---|---|
| Add an optional field | ✅ | Add it to the `.avsc` **with a default**, to the record and to `AvroEventMapper`. Schema Registry checks BACKWARD compatibility when `kafka-init.sh` registers the new version; old consumers ignore the field (Avro schema resolution) |
| Add a new event type | ✅ | New `.avsc` + record + both `AvroEventMapper` directions; `kafka-init.sh` picks the file up. Old consumers hit the `isDefault` handler and ignore it |
| Rename/remove a field, change a type or meaning | ❌ | Rejected by the registry (409). Publish a new event type, or a new topic (`.v2`) and run both during migration |
| Rename an Avro record or namespace | ❌ | The full name is the subject: it would be a new, unrelated contract |

`AvroRoundTripTests` (shop-event-avro) round-trips every event through serializer → registry → deserializer and
checks that the `.avsc` files are exactly the schemas the generated classes write. `ContractSerializationTests`
still round-trips every record through JSON, because the outbox (`event_publication`) stores events as JSON.
