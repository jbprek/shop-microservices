package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
	@ApiErrorResponses.RuleViolation
	@PostMapping
	ResponseEntity<ProductView> register(@Valid @RequestBody RegisterProductRequest request) {

		var product = products.register(
				new RegisterProductCommand(request.sku(), request.name(), request.price(), request.currency(),
						request.categoryId(), request.subcategoryId(), request.imageUrl(), request.description()));

		return ResponseEntity.created(URI.create("/api/products/" + product.id())).body(product);
	}

	@Operation(summary = "List products",
			description = "Without filters all products. `categoryId` lists a category including all its "
					+ "subcategories; `subcategoryId` lists only that subcategory (if `categoryId` is also given, it "
					+ "must be the subcategory's parent).")
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@GetMapping
	List<ProductView> all(
			@Parameter(description = "Top-level category id") @RequestParam(required = false) UUID categoryId,
			@Parameter(description = "Subcategory id") @RequestParam(required = false) UUID subcategoryId) {
		return products.search(new ProductSearchQuery(categoryId, subcategoryId));
	}

	@Operation(summary = "Get a product")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}")
	ProductView one(@Parameter(description = "Product id") @PathVariable UUID id) {
		return products.get(id);
	}

	@Operation(summary = "Change the list price",
			description = "Affects only orders placed afterwards – existing orders keep their captured price. "
					+ "Not allowed for discontinued products.")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@PutMapping("/{id}/price")
	ProductView changePrice(@Parameter(description = "Product id") @PathVariable UUID id,
			@Valid @RequestBody ChangePriceRequest request) {
		return products.changePrice(new ChangePriceCommand(id, request.price(), request.currency()));
	}

	@Operation(summary = "Discontinue a product",
			description = "Irreversible and idempotent. The product can no longer be ordered or repriced.")
	@ApiErrorResponses.NotFound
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
			@Schema(description = "Top-level category id (optional)") UUID categoryId,
			@Schema(description = "Subcategory id (optional); requires categoryId and must be its child")
			UUID subcategoryId,
			@Schema(description = "Absolute http(s) URL of the product image",
					example = "https://cdn.example.com/img/mug-001.jpg") @Size(max = 2048) String imageUrl,
			@Schema(example = "Stoneware mug, 350 ml, dishwasher safe.") @Size(max = 4000) String description) {}

	@Schema(name = "ChangePriceRequest")
	record ChangePriceRequest(
			@Schema(example = "5.20") @NotNull @Positive BigDecimal price,
			@Schema(description = "ISO 4217 code", example = "EUR") @NotBlank @Size(min = 3, max = 3) String currency) {}
}
