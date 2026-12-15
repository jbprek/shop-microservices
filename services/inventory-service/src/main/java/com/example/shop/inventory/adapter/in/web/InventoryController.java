package com.example.shop.inventory.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.inventory.port.in.InventoryManagement;
import com.example.shop.inventory.port.in.dto.StockView;


@Tag(name = "Inventory", description = "Stock per product: on hand, reserved for orders, available")
@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
@RestController
@RequestMapping("/api/inventory")
class InventoryController {

	private final InventoryManagement inventory;

	InventoryController(InventoryManagement inventory) {
		this.inventory = inventory;
	}

	@Operation(summary = "List stock of all tracked products")
	@GetMapping
	List<StockView> all() {
		return inventory.findAll();
	}

	@Operation(summary = "Get stock of a product",
			description = "Returns 404 until inventory has processed the product's `ProductRegistered` event.")
	@ApiErrorResponses.NotFound
	@GetMapping("/{productId}")
	ResponseEntity<StockView> one(@Parameter(description = "Product id") @PathVariable UUID productId) {
		return ResponseEntity.of(inventory.find(productId));
	}

	@Operation(summary = "Receive goods", description = "Increases stock on hand.")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@PostMapping("/{productId}/receipts")
	StockView receive(@Parameter(description = "Product id") @PathVariable UUID productId,
			@Valid @RequestBody ReceiptRequest request) {
		return inventory.receive(productId, request.quantity());
	}

	@Schema(name = "ReceiptRequest")
	record ReceiptRequest(@Schema(example = "10", minimum = "1", maximum = "100000") @Min(1) @Max(100_000) int quantity) {}
}
