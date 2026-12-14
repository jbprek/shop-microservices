package com.example.shop.inventory.adapter.in.messaging;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.inventory.adapter.in.messaging.entity.ProcessedEvent;

interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {}
