package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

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

@Tag(name = "Categories", description = "Two-level product category hierarchy: categories and their subcategories")
@RestController
@RequestMapping("/api/categories")
class CategoryController {

	private final CategoryManagement categories;

	CategoryController(CategoryManagement categories) {
		this.categories = categories;
	}

	@Operation(summary = "Create a category or subcategory",
			description = "Without `parentId` a top-level category is created; with it, a subcategory of that "
					+ "(top-level) category. Names are unique per level, ignoring case.")
	@ApiResponse(responseCode = "201", description = "Category created")
	@ApiErrorResponses.BadRequest
	@ApiErrorResponses.NotFound
	@ApiErrorResponses.RuleViolation
	@PostMapping
	ResponseEntity<CategoryView> create(@Valid @RequestBody CreateCategoryRequest request) {

		var category = categories.create(new CreateCategoryCommand(request.name(), request.parentId()));

		return ResponseEntity.created(URI.create("/api/categories/" + category.id())).body(category);
	}

	@Operation(summary = "List all categories and subcategories")
	@GetMapping
	List<CategoryView> all() {
		return categories.findAll();
	}

	@Operation(summary = "Get a category")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}")
	CategoryView one(@Parameter(description = "Category id") @PathVariable UUID id) {
		return categories.get(id);
	}

	@Operation(summary = "List the subcategories of a category")
	@ApiErrorResponses.NotFound
	@GetMapping("/{id}/subcategories")
	List<CategoryView> subcategories(@Parameter(description = "Category id") @PathVariable UUID id) {
		return categories.subcategories(id);
	}

	@Schema(name = "CreateCategoryRequest")
	record CreateCategoryRequest(
			@Schema(example = "Kitchen") @NotBlank @Size(max = 100) String name,
			@Schema(description = "Parent (top-level) category; omit for a top-level category") UUID parentId) {}
}
