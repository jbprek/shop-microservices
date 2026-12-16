package com.example.shop.orders.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.platform.kernel.PageRequest;
import com.example.platform.kernel.ResourceNotFoundException;
import com.example.platform.security.Roles;
import com.example.platform.security.ShopSecurity;
import com.example.shop.orders.port.in.OrderManagement;
import com.example.shop.orders.port.in.dto.OrderSearch;
import com.example.shop.orders.port.in.dto.OrderView;
import com.example.shop.orders.port.in.dto.PlaceOrderCommand;


/**
 * Orders over REST. The customer is the caller: {@code customerId} is the token's subject, never taken from the
 * request. A customer (USER) sees and cancels only their own orders, a MANAGER everyone's (docs/adr/0023); someone
 * else's order answers 404, as if it did not exist.
 */
@Tag(name = "Orders", description = "Customer orders: PLACED → CONFIRMED | REJECTED (async, by inventory) → COMPLETED; cancellable while PLACED or CONFIRMED")
@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
@RestController
@RequestMapping("/api/orders")
class OrderController {

	private final OrderManagement orders;
	private final ShopSecurity security;

	OrderController(OrderManagement orders, ShopSecurity security) {
		this.orders = orders;
		this.security = security;
	}

	@Operation(summary = "Place an order",
			description = """
					Prices are taken from the local product replica (kept in sync from catalog events) and \
					captured on the order. Items for the same product are merged into one line. The order starts \
					as `PLACED`; it becomes `CONFIRMED` or `REJECTED` **asynchronously** once the inventory \
					service has tried to reserve stock. The order belongs to the caller (the token's subject). \
					Role `user`.""")
	@ApiResponse(responseCode = "201", description = "Order placed")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.RuleViolation
	@PostMapping
	ResponseEntity<OrderView> place(@Valid @RequestBody PlaceOrderRequest request, Authentication caller) {

		var command = new PlaceOrderCommand(caller.getName(), displayName(caller), request.items().stream()
				.map(it -> new PlaceOrderCommand.Item(it.productId(), it.quantity()))
				.toList());

		var order = orders.place(command);

		return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
	}

	@Operation(summary = "Get an order", description = "A customer gets only their own orders; a manager any.")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}")
	OrderView one(@Parameter(description = "Order id") @PathVariable UUID id, Authentication caller) {
		return visibleTo(caller, id);
	}

	@Operation(summary = "List a customer's orders",
			description = "Newest first. A customer gets their own orders (`customerId` is ignored); a manager must "
					+ "name the customer.")
	@ApiErrorResponses.BadRequest
	@GetMapping
	List<OrderView> byCustomer(
			@Parameter(description = "Customer id (token subject); required for managers")
			@RequestParam(required = false) String customerId, Authentication caller) {

		if (!isManager(caller)) {
			return orders.findByCustomer(caller.getName());
		}
		if (!StringUtils.hasText(customerId)) {
			throw new IllegalArgumentException("customerId is required");
		}
		return orders.findByCustomer(customerId);
	}

	@Operation(summary = "Search all orders",
			description = "Every customer's orders, newest first, paged. Optionally only one status and/or customers whose "
					+ "name contains `customer` (ignoring case). Role `manager`.")
	@ApiErrorResponses.BadRequest
	@GetMapping("/search")
	PageResponse<OrderView> search(
			@Parameter(description = "PLACED, CONFIRMED, REJECTED, CANCELLED or COMPLETED") @RequestParam(required = false) String status,
			@Parameter(description = "Part of the customer's name") @RequestParam(required = false) String customer,
			@Parameter(description = "Zero-based page number") @RequestParam(defaultValue = "0") @PositiveOrZero int page,
			@Parameter(description = "Orders per page, at most " + PageRequest.MAX_SIZE)
			@RequestParam(defaultValue = "" + PageRequest.DEFAULT_SIZE) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {
		return PageResponse.of(orders.search(new OrderSearch(status, customer), PageRequest.of(page, size)));
	}

	@Operation(summary = "Cancel an order",
			description = "`PLACED` and `CONFIRMED` orders can be cancelled. Publishes `OrderCancelled`; reserved stock is "
					+ "released asynchronously by the inventory service. A customer cancels only their own orders; a "
					+ "manager any.")
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@PostMapping("/{id}/cancel")
	OrderView cancel(@Parameter(description = "Order id") @PathVariable UUID id,
			@RequestBody(required = false) CancelOrderRequest request, Authentication caller) {

		visibleTo(caller, id);

		return orders.cancel(id, request == null ? null : request.reason());
	}

	@Operation(summary = "Complete an order", description = "Only `CONFIRMED` orders can be completed. Role `manager`.")
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@PostMapping("/{id}/complete")
	OrderView complete(@Parameter(description = "Order id") @PathVariable UUID id) {
		return orders.complete(id);
	}

	/**
	 * The order, if the caller may see it: a manager sees every order, a customer only their own. Someone else's order
	 * is reported as missing, so customers cannot probe for order ids.
	 */
	private OrderView visibleTo(Authentication caller, UUID id) {

		var order = orders.get(id);

		if (!isManager(caller) && !order.customerId().equals(caller.getName())) {
			throw new ResourceNotFoundException("Order %s not found".formatted(id));
		}
		return order;
	}

	/** How staff see the customer: the username of the token, if it has one. */
	private static String displayName(Authentication caller) {
		return caller instanceof JwtAuthenticationToken jwt ? jwt.getToken().getClaimAsString("preferred_username") : null;
	}

	private boolean isManager(Authentication caller) {
		return security.hasRole(caller, Roles.MANAGER);
	}

	@Schema(name = "PlaceOrderRequest")
	record PlaceOrderRequest(@NotEmpty List<@Valid ItemRequest> items) {}

	@Schema(name = "OrderItemRequest")
	record ItemRequest(
			@NotNull UUID productId,
			@Schema(minimum = "1", maximum = "999", example = "2") @Min(1) @Max(999) int quantity) {}

	@Schema(name = "CancelOrderRequest")
	record CancelOrderRequest(@Schema(example = "Changed my mind") String reason) {}
}
