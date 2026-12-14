package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.platform.events.Topics;
import com.jayway.jsonpath.JsonPath;

/**
 * Categories via REST and listing products filtered by category / subcategory.
 * Names are made unique per test run because the in-memory database is shared by all tests of the context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = Topics.CATALOG_PRODUCTS)
class CategorySearchIntegrationTests {

	@Autowired MockMvcTester mvc;

	String kitchen, mugs, plates, garden, tools;
	String mug, plate, kitchenOnly, shovel;

	@BeforeEach
	void setUp() throws Exception {

		kitchen = createCategory("Kitchen", null);
		mugs = createCategory("Mugs", kitchen);
		plates = createCategory("Plates", kitchen);
		garden = createCategory("Garden", null);
		tools = createCategory("Tools", garden);

		mug = registerProduct(kitchen, mugs);
		plate = registerProduct(kitchen, plates);
		kitchenOnly = registerProduct(kitchen, null);
		shovel = registerProduct(garden, tools);
	}

	@Test
	void filtersByCategoryIncludingSubcategories() throws Exception {
		assertThat(productIds("?categoryId=" + kitchen)).containsExactlyInAnyOrder(mug, plate, kitchenOnly);
		assertThat(productIds("?categoryId=" + garden)).containsExactly(shovel);
	}

	@Test
	void filtersBySubcategory() throws Exception {
		assertThat(productIds("?subcategoryId=" + mugs)).containsExactly(mug);
		assertThat(productIds("?categoryId=" + kitchen + "&subcategoryId=" + plates)).containsExactly(plate);
	}

	@Test
	void listsAllWithoutFilter() throws Exception {
		assertThat(productIds("")).contains(mug, plate, kitchenOnly, shovel);
	}

	@Test
	void rejectsUnknownOrMismatchedCategories() {

		assertThat(mvc.get().uri("/api/products?categoryId=" + UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.get().uri("/api/products?subcategoryId=" + UUID.randomUUID()))
				.hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.get().uri("/api/products?categoryId=" + garden + "&subcategoryId=" + mugs))
				.hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
	}

	@Test
	void returnsDetailsOfRegisteredProduct() {

		assertThat(mvc.get().uri("/api/products/{id}", mug)).hasStatusOk().bodyJson()
				.hasPathSatisfying("$.categoryId", v -> v.assertThat().isEqualTo(kitchen))
				.hasPathSatisfying("$.subcategoryId", v -> v.assertThat().isEqualTo(mugs))
				.hasPathSatisfying("$.imageUrl", v -> v.assertThat().isEqualTo("https://cdn.example.com/p.jpg"))
				.hasPathSatisfying("$.description", v -> v.assertThat().isEqualTo("A fine product"));
	}

	@Test
	void rejectsInvalidCategoryAssignment() {

		// subcategory of another category
		assertThat(postProduct(garden, mugs)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		// subcategory without category
		assertThat(postProduct(null, mugs)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		// subcategory passed as category
		assertThat(postProduct(mugs, null)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		// unknown category
		assertThat(postProduct(UUID.randomUUID().toString(), null)).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void managesCategoryHierarchy() throws Exception {

		var result = mvc.get().uri("/api/categories/{id}/subcategories", kitchen).exchange();
		assertThat(result).hasStatusOk();
		List<String> children = JsonPath.read(result.getResponse().getContentAsString(), "$[*].id");
		assertThat(children).containsExactlyInAnyOrder(mugs, plates);

		assertThat(mvc.get().uri("/api/categories/{id}/subcategories", UUID.randomUUID()))
				.hasStatus(HttpStatus.NOT_FOUND);

		// duplicate name on the same level (case-insensitive) and a third level are rejected
		var duplicateName = JsonPath.read(mvc.get().uri("/api/categories/{id}", mugs).exchange().getResponse()
				.getContentAsString(), "$.name").toString().toUpperCase();
		assertThat(postCategory(duplicateName, kitchen)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		assertThat(postCategory("Espresso", mugs)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		assertThat(postCategory(" ", null)).hasStatus(HttpStatus.BAD_REQUEST);
	}

	private List<String> productIds(String query) throws Exception {

		var result = mvc.get().uri("/api/products" + query).exchange();
		assertThat(result).hasStatusOk();

		return JsonPath.read(result.getResponse().getContentAsString(), "$[*].id");
	}

	private String createCategory(String name, String parentId) throws Exception {

		var result = postCategory(name + "-" + UUID.randomUUID().toString().substring(0, 8), parentId).exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder postCategory(String name, String parentId) {

		var parent = parentId == null ? "null" : "\"" + parentId + "\"";

		return mvc.post().uri("/api/categories").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"name\": \"%s\", \"parentId\": %s }".formatted(name, parent));
	}

	private String registerProduct(String categoryId, String subcategoryId) throws Exception {

		var result = postProduct(categoryId, subcategoryId).exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder postProduct(String categoryId, String subcategoryId) {

		var sku = "P-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

		return mvc.post().uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
				{ "sku": "%s", "name": "Product", "price": 4.50, "currency": "EUR",
				  "categoryId": %s, "subcategoryId": %s,
				  "imageUrl": "https://cdn.example.com/p.jpg", "description": "A fine product" }"""
				.formatted(sku, json(categoryId), json(subcategoryId)));
	}

	private static String json(String id) {
		return id == null ? "null" : "\"" + id + "\"";
	}
}
