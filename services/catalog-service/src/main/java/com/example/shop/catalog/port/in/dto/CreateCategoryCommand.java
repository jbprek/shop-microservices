package com.example.shop.catalog.port.in.dto;

import java.util.UUID;

/**
 * @param parentId {@code null} to create a top-level category
 */
public record CreateCategoryCommand(String name, UUID parentId) {}
