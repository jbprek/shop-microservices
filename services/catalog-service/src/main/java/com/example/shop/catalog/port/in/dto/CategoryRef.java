package com.example.shop.catalog.port.in.dto;

import java.util.UUID;

/**
 * One segment of a category path.
 */
public record CategoryRef(UUID id, String name) {}
