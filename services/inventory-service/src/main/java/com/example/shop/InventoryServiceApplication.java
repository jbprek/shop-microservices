package com.example.shop;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Inventory service: owns stock, reserves and releases it in reaction to order events.
 * <p>
 * {@link EnableAsync}: Spring Modulith externalizes events from an asynchronous listener after commit.
 * {@link EnableScheduling}: failed event publications are resubmitted periodically (OutboxResubmission).
 * {@link EnableResilientMethods}: {@code @Retryable} and {@code @ConcurrencyLimit} (docs/adr/0016).
 */
@EnableAsync
@EnableScheduling
@EnableResilientMethods
@SpringBootApplication
public class InventoryServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(InventoryServiceApplication.class, args);
	}

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}
}
