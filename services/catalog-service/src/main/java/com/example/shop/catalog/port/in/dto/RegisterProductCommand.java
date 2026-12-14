package com.example.shop.catalog.port.in.dto;

import java.math.BigDecimal;

public record RegisterProductCommand(String sku, String name, BigDecimal price, String currency) {}
