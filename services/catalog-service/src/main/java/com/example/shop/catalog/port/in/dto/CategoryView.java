package com.example.shop.catalog.port.in.dto;

import java.util.UUID;

/**
 * Read model of a category; {@code parentId} is {@code null} for a top-level category.
 */
public record CategoryView(UUID id, String name, UUID parentId) {}
