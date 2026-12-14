package com.example.shop.orders.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.orders.port.in.OrderManagement;
import com.example.shop.orders.port.in.dto.OrderView;
import com.example.shop.orders.port.in.dto.PlaceOrderCommand;


@Tag(name = "Orders", description = "Customer orders: PLACED → CONFIRMED | REJECTED (async, by inventory) → COMPLETED; cancellable while PLACED or CONFIRMED")
@RestController
@RequestMapping("/api/orders")
class OrderController {

	private final OrderManagement orders;

	OrderController(OrderManagement orders) {
		this.orders = orders;
	}

	@Operation(summary = "Place an order",
			description = """
					Prices are taken from the local product replica (kept in sync from catalog events) and \
					captured on the order. Items for the same product are merged into one line. The order starts \
					as `PLACED`; it becomes `CONFIRMED` or `REJECTED` **asynchronously** once the inventory \
					service has tried to reserve stock.""")
	@ApiResponse(responseCode = "201", description = "Order placed")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.RuleViolation
	@PostMapping
	ResponseEntity<OrderView> place(@Valid @RequestBody PlaceOrderRequest request) {

		var command = new PlaceOrderCommand(request.customerId(), request.items().stream()
				.map(it -> new PlaceOrderCommand.Item(it.productId(), it.quantity()))
				.toList());

		var order = orders.place(command);

		return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
	}

	@Operation(summary = "Get an order")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}")
	OrderView one(@Parameter(description = "Order id") @PathVariable UUID id) {
		return orders.get(id);
	}

	@Operation(summary = "List a customer's orders", description = "Newest first.")
	@GetMapping
	List<OrderView> byCustomer(@Parameter(description = "Customer id", example = "alice") @RequestParam String customerId) {
		return orders.findByCustomer(customerId);
	}

	@Operation(summary = "Cancel an order",
			description = "`PLACED` and `CONFIRMED` orders can be cancelled. Publishes `OrderCancelled`; reserved stock is "
					+ "released asynchronously by the inventory service.")
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@PostMapping("/{id}/cancel")
	OrderView cancel(@Parameter(description = "Order id") @PathVariable UUID id,
			@RequestBody(required = false) CancelOrderRequest request) {
		return orders.cancel(id, request == null ? null : request.reason());
	}

	@Operation(summary = "Complete an order", description = "Only `CONFIRMED` orders can be completed.")
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@PostMapping("/{id}/complete")
	OrderView complete(@Parameter(description = "Order id") @PathVariable UUID id) {
		return orders.complete(id);
	}

	@Schema(name = "PlaceOrderRequest")
	record PlaceOrderRequest(
			@Schema(example = "alice") @NotBlank String customerId,
			@NotEmpty List<@Valid ItemRequest> items) {}

	@Schema(name = "OrderItemRequest")
	record ItemRequest(
			@NotNull UUID productId,
			@Schema(minimum = "1", maximum = "999", example = "2") @Min(1) @Max(999) int quantity) {}

	@Schema(name = "CancelOrderRequest")
	record CancelOrderRequest(@Schema(example = "Changed my mind") String reason) {}
}
