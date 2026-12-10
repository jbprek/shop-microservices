/**
 * Application services of the catalog: orchestrate use cases by loading aggregates through secondary ports, invoking
 * domain behaviour, persisting and publishing the resulting domain events. Transaction boundary = one use case.
 */
@org.jmolecules.architecture.hexagonal.Application
package com.example.shop.catalog.application;
