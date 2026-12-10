/**
 * Kafka consumer adapter: translates integration events of other services into calls on this service's primary
 * ports. Contains the idempotent-consumer (inbox) infrastructure and the consumer error handling.
 */
@org.jmolecules.architecture.hexagonal.PrimaryAdapter
package com.example.shop.inventory.adapter.in.messaging;
