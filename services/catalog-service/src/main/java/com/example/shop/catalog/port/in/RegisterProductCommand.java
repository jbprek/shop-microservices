package com.example.shop.catalog.port.in;

import java.math.BigDecimal;

public record RegisterProductCommand(String sku, String name, BigDecimal price, String currency) {}
