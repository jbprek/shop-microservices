package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.platform.kernel.PageRequest;
import com.example.shop.catalog.port.in.dto.ChangePriceCommand;
import com.example.shop.catalog.port.in.ProductManagement;
import com.example.shop.catalog.port.in.dto.ProductSearchQuery;
import com.example.shop.catalog.port.in.dto.ProductView;
import com.example.shop.catalog.port.in.dto.RegisterProductCommand;


@Tag(name = "Products", description = "Product Catalog – what we sell and at which list price")
@RestController
@RequestMapping("/api/products")
class ProductController {

	private final ProductManagement products;

	ProductController(ProductManagement products) {
		this.products = products;
	}

	@Operation(summary = "Register a product",
			description = "Adds a product to the catalog. Publishes `ProductRegistered`; inventory starts tracking "
					+ "stock for it asynchronously.")
	@ApiResponse(responseCode = "201", description = "Product registered")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
	@PostMapping
	ResponseEntity<ProductView> register(@Valid @RequestBody RegisterProductRequest request) {

		var product = products.register(
				new RegisterProductCommand(request.sku(), request.name(), request.price(), request.currency(),
						request.categoryId(), request.imageUrl(), request.description()));

		return ResponseEntity.created(URI.create("/api/products/" + product.id())).body(product);
	}

	@Operation(summary = "List products",
			description = "Paged, ordered by name. Without filter all products. With `categoryId`, the products in "
					+ "that category or any category below it, e.g. `Peripherals` also finds products in "
					+ "`Peripherals > Input devices > Mouse`. Each product carries its full category path.")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@GetMapping
	PageResponse<ProductView> all(
			@Parameter(description = "Category id; includes all categories below it")
			@RequestParam(required = false) UUID categoryId,
			@Parameter(description = "Zero-based page number") @RequestParam(defaultValue = "0") @PositiveOrZero int page,
			@Parameter(description = "Products per page, at most " + PageRequest.MAX_SIZE)
			@RequestParam(defaultValue = "" + PageRequest.DEFAULT_SIZE) @Min(1) @Max(PageRequest.MAX_SIZE) int size) {
		return PageResponse.of(products.search(new ProductSearchQuery(categoryId), PageRequest.of(page, size)));
	}

	@Operation(summary = "Get a product")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}")
	ProductView one(@Parameter(description = "Product id") @PathVariable UUID id) {
		return products.get(id);
	}

	@Operation(summary = "Get a product by SKU", description = "The SKU is matched case-insensitively.")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@GetMapping("/by-sku/{sku}")
	ResponseEntity<ProductView> bySku(@Parameter(description = "Stock keeping unit", example = "MUG-001")
			@PathVariable String sku) {
		return ResponseEntity.of(products.findBySku(sku));
	}

	@Operation(summary = "Change the list price",
			description = "Affects only orders placed afterwards – existing orders keep their captured price. "
					+ "Not allowed for discontinued products.")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
	@PutMapping("/{id}/price")
	ProductView changePrice(@Parameter(description = "Product id") @PathVariable UUID id,
			@Valid @RequestBody ChangePriceRequest request) {
		return products.changePrice(new ChangePriceCommand(id, request.price(), request.currency()));
	}

	@Operation(summary = "Discontinue a product",
			description = "Irreversible and idempotent. The product can no longer be ordered or repriced.")
	@ApiErrorResponses.NotFound
	@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25,
			multiplier = 2)
	@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
	@PostMapping("/{id}/discontinue")
	ProductView discontinue(@Parameter(description = "Product id") @PathVariable UUID id) {
		return products.discontinue(id);
	}

	@Schema(name = "RegisterProductRequest")
	record RegisterProductRequest(
			@Schema(description = "Stock keeping unit, 3–32 of A-Z, 0-9 and '-'; normalised to upper case",
					example = "MUG-001") @NotBlank String sku,
			@Schema(example = "Coffee mug") @NotBlank @Size(max = 200) String name,
			@Schema(example = "4.50") @NotNull @Positive BigDecimal price,
			@Schema(description = "ISO 4217 code", example = "EUR") @NotBlank @Size(min = 3, max = 3) String currency,
			@Schema(description = "Leaf category of the product, e.g. the id of `Mouse` (a category without "
					+ "subcategories)") @NotNull UUID categoryId,
			@Schema(description = "Absolute http(s) URL of the product image",
					example = "https://cdn.example.com/img/mug-001.jpg") @Size(max = 2048) String imageUrl,
			@Schema(example = "Stoneware mug, 350 ml, dishwasher safe.") @Size(max = 4000) String description) {}

	@Schema(name = "ChangePriceRequest")
	record ChangePriceRequest(
			@Schema(example = "5.20") @NotNull @Positive BigDecimal price,
			@Schema(description = "ISO 4217 code", example = "EUR") @NotBlank @Size(min = 3, max = 3) String currency) {}
}
