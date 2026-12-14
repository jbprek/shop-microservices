# Messaging

## Topics

| Topic | Owner (only writer) | Key | Events | Readers |
|---|---|---|---|---|
| `shop.catalog.products.v1` | catalog-service | productId | `ProductRegistered`, `ProductPriceChanged`, `ProductDiscontinued` | orders, inventory |
| `shop.orders.orders.v1` | orders-service | orderId | `OrderPlaced`, `OrderConfirmed`, `OrderRejected`, `OrderCancelled`, `OrderCompleted` | inventory |
| `shop.inventory.reservations.v1` | inventory-service | orderId | `StockReserved`, `StockReservationFailed` | orders |
| `<topic>.<service>-dlt` | the consuming service | as source | records that failed 4 retries, or failed permanently at once | operators |

Names are constants in `com.example.platform.events.Topics`. Topics are created by the services at startup
(`NewTopic` beans, 3 partitions, replication factor from `shop.kafka.replicas`); broker auto-creation is disabled.

## Event catalogue

All events implement `IntegrationEvent` (`eventId`, `occurredAt`, `partitionKey()`), live in
`platform/shop-event-contracts`, and are JSON records.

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

Example on the wire (value; the header `__TypeId__` holds the class name):

```json
{
  "eventId": "6f0c0c9e-1f7a-4f0e-9b7e-8a3e8a1b2c3d",
  "occurredAt": "2026-12-08T09:15:02.481Z",
  "orderId": "0b8f4b4e-3b8e-4c55-9d2b-5b1f6f5a9e21",
  "customerId": "alice",
  "items": [ { "productId": "c1d2…", "quantity": 3 } ],
  "total": 13.50,
  "currency": "EUR"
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

* **Deserialization:** `ErrorHandlingDeserializer` → `JacksonJsonDeserializer`, type from the `__TypeId__` header,
  restricted to the contract packages (`spring.json.trusted.packages`). `@KafkaHandler` dispatches by type.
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
| Add an optional field | ✅ | Consumers on the old library ignore unknown properties (Jackson default in Spring Kafka's deserializer: unknown properties are ignored) – verify with a contract test before relying on it |
| Add a new event type | ✅ | Old consumers hit the `isDefault` handler and ignore it |
| Rename/remove a field, change a type or meaning | ❌ | Publish a new event type, or a new topic (`.v2`) and run both during migration |
| Move an event to another package | ❌ | The class name is the type header |

`ContractSerializationTests` in the contracts library round-trips every event through JSON.
