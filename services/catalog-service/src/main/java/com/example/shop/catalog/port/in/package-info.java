/**
 * Driving (primary) ports of the catalog: the use cases offered to the catalog's own primary adapters.
 * <p>
 * Contains only interfaces and plain DTOs – never domain types – so adapters cannot couple to the model.
 */
@org.jmolecules.architecture.hexagonal.PrimaryPort
package com.example.shop.catalog.port.in;
