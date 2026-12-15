package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.jayway.jsonpath.JsonPath;

/**
 * CSV import through the REST adapter: rows go through the regular use cases, so every change reaches Kafka; imports
 * are idempotent upserts and report bad rows without stopping the others.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = Topics.CATALOG_PRODUCTS)
class CatalogImportIntegrationTests {

	@Autowired MockMvcTester mvc;
	@Autowired EmbeddedKafkaBroker broker;
	@Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistry;

	/** Names and SKUs carry a run id: the tests share one database. */
	final String run = UUID.randomUUID().toString().substring(0, 8).toUpperCase();

	@Test
	void importsCategoriesIdempotently() throws Exception {

		var csv = """
				path
				Hardware %1$s > Peripherals > Mouse
				hardware %1$s > PERIPHERALS > Keyboard

				Hardware %1$s >  > Broken
				""".formatted(run);

		var first = importCsv("categories", csv);
		assertThat(first).containsEntry("rows", 3).containsEntry("applied", 2).containsEntry("unchanged", 0)
				.containsEntry("failed", 1);
		assertThat(issues(first)).singleElement().satisfies(issue -> {
			assertThat(issue).containsEntry("row", 3).containsEntry("severity", "ERROR");
			assertThat((String) issue.get("message")).contains("Invalid category path");
		});

		var again = importCsv("categories", csv.replace("Hardware %1$s >  > Broken\n".formatted(run), ""));
		assertThat(again).containsEntry("applied", 0).containsEntry("unchanged", 2);

		var keyboard = JsonPath.<List<String>> read(get("/api/categories"),
				"$[?(@.pathName == 'Hardware %s > Peripherals > Keyboard')].id".formatted(run));
		assertThat(keyboard).hasSize(1);
	}

	@Test
	void upsertsProductsBySkuAndPublishesEvents() throws Exception {

		importCsv("categories", "path\nGadgets %s > Mugs\n".formatted(run));

		var mug = "MUG-" + run;
		var cup = "CUP-" + run;
		var header = "sku,name,price,currency,category,imageUrl,description,status\n";
		var category = "Gadgets %s > Mugs".formatted(run);

		try (var probe = new TopicProbe(broker, schemaRegistry, Topics.CATALOG_PRODUCTS)) {

			var first = importCsv("products", header
					+ "%s,Coffee mug,4.50,EUR,%s,,\"Stoneware, 350 ml\",\n".formatted(mug, category)
					+ "%s,Tea cup,3.00,EUR,%s,,,ACTIVE\n".formatted(cup, category)
					+ "BAD SKU,Broken,1.00,EUR,%s,,,\n".formatted(category)
					+ "PLATE-%s,Plate,2.00,EUR,Gadgets %s > Nowhere,,,\n".formatted(run, run)
					+ "BOWL-%s,Bowl,abc,EUR,%s,,,\n".formatted(run, category));

			assertThat(first).containsEntry("rows", 5).containsEntry("applied", 2).containsEntry("failed", 3);
			assertThat(issues(first)).extracting(issue -> issue.get("row")).containsExactly(3, 4, 5);

			var mugId = productId(mug);
			probe.awaitEvent(ProductRegistered.class, mugId);
			assertThat(get("/api/products/" + mugId)).contains("Stoneware, 350 ml");

			// Same rows again: nothing changes
			var again = importCsv("products", header
					+ "%s,Coffee mug,4.50,EUR,%s,,\"Stoneware, 350 ml\",\n".formatted(mug, category));
			assertThat(again).containsEntry("applied", 0).containsEntry("unchanged", 1);
			assertThat(issues(again)).isEmpty();

			// Batch update: new price for the mug, the cup is discontinued, an unsupported rename is a warning
			var update = importCsv("products", header
					+ "%s,Coffee mug,5.20,EUR,%s,,\"Stoneware, 350 ml\",\n".formatted(mug, category)
					+ "%s,Tea cup (old),3.00,EUR,%s,,,DISCONTINUED\n".formatted(cup, category));

			assertThat(update).containsEntry("applied", 2).containsEntry("failed", 0);
			assertThat(issues(update)).singleElement().satisfies(issue -> {
				assertThat(issue).containsEntry("severity", "WARNING").containsEntry("key", cup);
				assertThat((String) issue.get("message")).contains("name");
			});

			assertThat(probe.awaitEvent(ProductPriceChanged.class, mugId).value().toString()).contains("price=5.2");
			probe.awaitEvent(ProductDiscontinued.class, productId(cup));

			// A discontinued product cannot come back
			var reactivate = importCsv("products", header
					+ "%s,Tea cup (old),3.00,EUR,%s,,,ACTIVE\n".formatted(cup, category));
			assertThat(reactivate).containsEntry("failed", 1);
		}
	}

	@Test
	void rejectsUnreadableFiles() {

		assertThat(mvc.post().with(Tokens.superuser()).uri("/api/imports/products").contentType("text/csv").content("sku,name\nA,B\n"))
				.hasStatus(HttpStatus.BAD_REQUEST).bodyText().contains("Missing CSV column(s): category, currency, price");

		assertThat(mvc.post().with(Tokens.superuser()).uri("/api/imports/categories").contentType("text/csv").content(""))
				.hasStatusOk().bodyJson().extractingPath("$.rows").isEqualTo(0);
	}

	private Map<String, Object> importCsv(String kind, String csv) throws Exception {

		var result = mvc.post().with(Tokens.superuser()).uri("/api/imports/{kind}", kind).contentType("text/csv").content(csv).exchange();

		assertThat(result).hasStatusOk();

		return JsonPath.read(result.getResponse().getContentAsString(), "$");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> issues(Map<String, Object> report) {
		return (List<Map<String, Object>>) report.get("issues");
	}

	private String productId(String sku) throws Exception {

		return JsonPath.read(get("/api/products/by-sku/" + sku.toLowerCase()), "$.id");
	}

	private String get(String uri) throws Exception {

		var result = mvc.get().uri(uri).exchange();

		assertThat(result).hasStatusOk();

		return result.getResponse().getContentAsString();
	}
}
