package com.example.shop.catalog.port.in;

import java.math.BigDecimal;
import java.util.UUID;

public record ChangePriceCommand(UUID productId, BigDecimal price, String currency) {}
