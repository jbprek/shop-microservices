package com.example.shop.orders.adapter.in.messaging;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {}
