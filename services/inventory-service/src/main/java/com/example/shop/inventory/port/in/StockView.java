package com.example.shop.inventory.port.in;

import java.util.UUID;

public record StockView(UUID productId, int onHand, int reserved, int available) {}
