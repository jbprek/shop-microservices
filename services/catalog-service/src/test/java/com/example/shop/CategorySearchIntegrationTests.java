package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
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
 * The category tree via REST, category paths in the read models and listing products by category (including every
 * category below it), page by page. Category names carry a per-test suffix because the in-memory database is shared by all tests
 * of the context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = Topics.CATALOG_PRODUCTS)
class CategorySearchIntegrationTests {

	@Autowired MockMvcTester mvc;

	String suffix = UUID.randomUUID().toString().substring(0, 8);

	// Hardware > Peripherals > Input devices > {Mouse, Keyboard}; Hardware > Peripherals > Monitors; Software
	String hardware, peripherals, inputDevices, mouse, keyboard, monitors, software;
	String mouseProduct, keyboardProduct, monitorProduct, softwareProduct;

	@BeforeEach
	void setUp() throws Exception {

		hardware = createCategory("Hardware", null);
		peripherals = createCategory("Peripherals", hardware);
		inputDevices = createCategory("Input devices", peripherals);
		mouse = createCategory("Mouse", inputDevices);
		keyboard = createCategory("Keyboard", inputDevices);
		monitors = createCategory("Monitors", peripherals);
		software = createCategory("Software", null);

		mouseProduct = registerProduct(mouse);
		keyboardProduct = registerProduct(keyboard);
		monitorProduct = registerProduct(monitors);
		softwareProduct = registerProduct(software);
	}

	@Test
	void filtersByCategoryIncludingAllDescendants() throws Exception {

		assertThat(productIds("?categoryId=" + hardware)).containsExactlyInAnyOrder(mouseProduct, keyboardProduct,
				monitorProduct);
		assertThat(productIds("?categoryId=" + inputDevices)).containsExactlyInAnyOrder(mouseProduct,
				keyboardProduct);
		assertThat(productIds("?categoryId=" + mouse)).containsExactly(mouseProduct);
		assertThat(productIds("?categoryId=" + software)).containsExactly(softwareProduct);
	}

	@Test
	void listsAllWithoutFilter() throws Exception {

		// other tests share the database, so walk through every page
		var all = new ArrayList<String>();
		var page = 0;
		String json;

		do {
			json = productsJson("?size=100&page=" + page++);
			all.addAll(JsonPath.read(json, "$.content[*].id"));
		}
		while ((Boolean) JsonPath.read(json, "$.hasNext"));

		assertThat(all).contains(mouseProduct, keyboardProduct, monitorProduct, softwareProduct).doesNotHaveDuplicates();
	}

	@Test
	void pagesOrderedByName() throws Exception {

		var books = createCategory("Books", null);
		for (var name : List.of("Echo", "Alpha", "Delta", "Bravo", "Charlie")) {
			registerProduct(books, name);
		}

		var first = productsJson("?categoryId=%s&size=2".formatted(books));
		assertThat((List<String>) JsonPath.read(first, "$.content[*].name")).containsExactly("Alpha", "Bravo");
		assertThat((Integer) JsonPath.read(first, "$.page")).isZero();
		assertThat((Integer) JsonPath.read(first, "$.size")).isEqualTo(2);
		assertThat((Integer) JsonPath.read(first, "$.totalElements")).isEqualTo(5);
		assertThat((Integer) JsonPath.read(first, "$.totalPages")).isEqualTo(3);
		assertThat((Boolean) JsonPath.read(first, "$.hasNext")).isTrue();

		var last = productsJson("?categoryId=%s&size=2&page=2".formatted(books));
		assertThat((List<String>) JsonPath.read(last, "$.content[*].name")).containsExactly("Echo");
		assertThat((Boolean) JsonPath.read(last, "$.hasNext")).isFalse();

		var beyond = productsJson("?categoryId=%s&size=2&page=7".formatted(books));
		assertThat((List<String>) JsonPath.read(beyond, "$.content")).isEmpty();
		assertThat((Integer) JsonPath.read(beyond, "$.totalElements")).isEqualTo(5);

		var defaults = productsJson("?categoryId=" + books);
		assertThat((Integer) JsonPath.read(defaults, "$.size")).isEqualTo(20);
	}

	@Test
	void rejectsInvalidPaging() {

		assertThat(mvc.get().uri("/api/products?page=-1")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(mvc.get().uri("/api/products?size=0")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(mvc.get().uri("/api/products?size=101")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(mvc.get().uri("/api/products?size=abc")).hasStatus(HttpStatus.BAD_REQUEST);
	}

	@Test
	void rejectsUnknownCategory() {

		assertThat(mvc.get().uri("/api/products?categoryId=" + UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(postProduct(UUID.randomUUID().toString())).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void productCarriesFullCategoryPath() throws Exception {

		var json = mvc.get().uri("/api/products/{id}", mouseProduct).exchange().getResponse().getContentAsString();

		assertThat((String) JsonPath.read(json, "$.categoryId")).isEqualTo(mouse);
		assertThat((List<String>) JsonPath.read(json, "$.categoryPath[*].id")).containsExactly(hardware, peripherals,
				inputDevices, mouse);
		assertThat((String) JsonPath.read(json, "$.categoryPathName")).isEqualTo(
				"Hardware-%1$s > Peripherals-%1$s > Input devices-%1$s > Mouse-%1$s".formatted(suffix));
		assertThat((String) JsonPath.read(json, "$.imageUrl")).isEqualTo("https://cdn.example.com/p.jpg");
		assertThat((String) JsonPath.read(json, "$.description")).isEqualTo("A fine product");
	}

	@Test
	void requiresLeafCategoryForProducts() {

		assertThat(postProduct(null)).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(postProduct(inputDevices)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		assertThat(postProduct(hardware)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
	}

	@Test
	void onlyCategoriesWithoutProductsCanGetChildren() throws Exception {

		assertThat(postCategory("Gaming mice-" + suffix, mouse)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

		// an empty leaf can still be split further
		var cables = createCategory("Cables", hardware);
		assertThat(postCategory("USB cables-" + suffix, cables)).hasStatus(HttpStatus.CREATED);
	}

	@Test
	void managesCategoryTree() throws Exception {

		var category = mvc.get().uri("/api/categories/{id}", keyboard).exchange().getResponse().getContentAsString();
		assertThat((String) JsonPath.read(category, "$.parentId")).isEqualTo(inputDevices);
		assertThat((List<String>) JsonPath.read(category, "$.path[*].id")).containsExactly(hardware, peripherals,
				inputDevices, keyboard);

		var children = mvc.get().uri("/api/categories/{id}/children", peripherals).exchange();
		assertThat(children).hasStatusOk();
		assertThat((List<String>) JsonPath.read(children.getResponse().getContentAsString(), "$[*].id"))
				.containsExactlyInAnyOrder(inputDevices, monitors);

		assertThat(mvc.get().uri("/api/categories/{id}/children", UUID.randomUUID()))
				.hasStatus(HttpStatus.NOT_FOUND);

		// a sibling with the same name (ignoring case) is rejected; the same name elsewhere in the tree is fine
		assertThat(postCategory(("mouse-" + suffix).toUpperCase(), inputDevices))
				.hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		assertThat(postCategory("Mouse-" + suffix, hardware)).hasStatus(HttpStatus.CREATED);
		assertThat(postCategory(" ", null)).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(postCategory("Orphan", UUID.randomUUID().toString())).hasStatus(HttpStatus.NOT_FOUND);
	}

	private List<String> productIds(String query) throws Exception {
		return JsonPath.read(productsJson(query), "$.content[*].id");
	}

	private String productsJson(String query) throws Exception {

		var result = mvc.get().uri("/api/products" + query).exchange();
		assertThat(result).hasStatusOk();

		return result.getResponse().getContentAsString();
	}

	private String createCategory(String name, String parentId) throws Exception {

		var result = postCategory(name + "-" + suffix, parentId).exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder postCategory(String name, String parentId) {
		return mvc.post().with(Tokens.clerk()).uri("/api/categories").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"name\": \"%s\", \"parentId\": %s }".formatted(name, json(parentId)));
	}

	private String registerProduct(String categoryId) throws Exception {
		return registerProduct(categoryId, "Product");
	}

	private String registerProduct(String categoryId, String name) throws Exception {

		var result = postProduct(categoryId, name).exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder postProduct(String categoryId) {
		return postProduct(categoryId, "Product");
	}

	private MockMvcTester.MockMvcRequestBuilder postProduct(String categoryId, String name) {

		var sku = "P-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

		return mvc.post().with(Tokens.clerk()).uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
				{ "sku": "%s", "name": "%s", "price": 4.50, "currency": "EUR", "categoryId": %s,
				  "imageUrl": "https://cdn.example.com/p.jpg", "description": "A fine product" }"""
				.formatted(sku, name, json(categoryId)));
	}

	private static String json(String id) {
		return id == null ? "null" : "\"" + id + "\"";
	}
}
