package com.example.platform.events.orders;

import java.util.UUID;

public record OrderedItem(UUID productId, int quantity) {}
