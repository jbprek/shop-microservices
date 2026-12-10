/**
 * Kafka publishing adapter: routes this service's integration events from Spring Modulith's Event Publication
 * Registry (transactional outbox) to the service's topic.
 */
@org.jmolecules.architecture.hexagonal.SecondaryAdapter
package com.example.shop.catalog.adapter.out.messaging;
