package com.example.shop.inventory.port.in.dto;

import java.util.UUID;

public record StockRequest(UUID productId, int quantity) {}
