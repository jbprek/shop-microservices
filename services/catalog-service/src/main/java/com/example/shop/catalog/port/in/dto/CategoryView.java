package com.example.shop.catalog.port.in.dto;

import java.util.List;
import java.util.UUID;

/**
 * Read model of a category.
 *
 * @param parentId {@code null} for a root category
 * @param path the categories from the root down to and including this one
 * @param pathName the path for display, e.g. {@code Hardware › Peripherals › Input devices › Mouse}
 */
public record CategoryView(UUID id, String name, UUID parentId, List<CategoryRef> path, String pathName) {}
