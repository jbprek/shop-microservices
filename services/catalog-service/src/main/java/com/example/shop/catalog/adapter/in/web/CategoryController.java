package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.catalog.port.in.CategoryManagement;
import com.example.shop.catalog.port.in.dto.CategoryView;
import com.example.shop.catalog.port.in.dto.CreateCategoryCommand;

@Tag(name = "Categories", description = "Category tree of any depth, e.g. Hardware > Peripherals > Input devices > Mouse")
@RestController
@RequestMapping("/api/categories")
class CategoryController {

	private final CategoryManagement categories;

	CategoryController(CategoryManagement categories) {
		this.categories = categories;
	}

	@Operation(summary = "Create a category",
			description = "Without `parentId` a root category is created; with it, a child of that category (any "
					+ "depth). Names are unique among siblings, ignoring case. A category that already has products cannot get "
					+ "children, because products belong to leaf categories only.")
	@ApiResponse(responseCode = "201", description = "Category created")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
	@PostMapping
	ResponseEntity<CategoryView> create(@Valid @RequestBody CreateCategoryRequest request) {

		var category = categories.create(new CreateCategoryCommand(request.name(), request.parentId()));

		return ResponseEntity.created(URI.create("/api/categories/" + category.id())).body(category);
	}

	@Operation(summary = "List all categories", description = "Each with its full path from the root.")
	@GetMapping
	List<CategoryView> all() {
		return categories.findAll();
	}

	@Operation(summary = "Get a category", description = "Includes its full path from the root.")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}")
	CategoryView one(@Parameter(description = "Category id") @PathVariable UUID id) {
		return categories.get(id);
	}

	@Operation(summary = "List the direct children of a category")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}/children")
	List<CategoryView> children(@Parameter(description = "Category id") @PathVariable UUID id) {
		return categories.children(id);
	}

	@Schema(name = "CreateCategoryRequest")
	record CreateCategoryRequest(
			@Schema(example = "Input devices") @NotBlank @Size(max = 100) String name,
			@Schema(description = "Parent category; omit for a root category") UUID parentId) {}
}
