package ma.marocsphere.modules.catalog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The customs data of a product (launch plan P2.2, D-97): asked from an artisan who ships abroad. */
class ProductCustomsTests extends ApiTest {

	static final String PRODUCTS = "/api/artisan/products";

	static final String COMPLETE = """
			{"hsCode":"6912.00 23","description":" Glazed clay cooking pot ","material":"Clay"}""";

	@Autowired
	ArtisanRepository artisans;

	User exporter;

	@BeforeEach
	void anArtisanWhoShipsAbroad() {
		exporter = artisan(true);
	}

	User artisan(boolean exports) {
		User u = user(Role.ARTISAN);
		artisans.save(new Artisan(u.getId(), Craft.POTTERY, "Safi", null, exports));
		return u;
	}

	void shipsAbroad(User u, boolean exports) {
		Artisan a = artisans.findByUserId(u.getId()).orElseThrow();
		a.setExportEligible(exports);
		artisans.save(a);
	}

	static String product(int stock, String customs) {
		return """
				{"name":"Tajine","category":"POTTERY_CERAMICS","sale":{"enabled":true,"price":35000,"stock":%d,
				 "weightGrams":800,"lengthCm":30,"widthCm":20,"heightCm":10,"customs":%s}}""".formatted(stock, customs);
	}

	String create(User u, String json) throws Exception {
		return read(postAs(u, PRODUCTS, json).andExpect(status().isCreated()), "$.data.id");
	}

	@Test
	void theCodeIsKeptAsDigitsAndTheOriginIsMoroccoByDefault() throws Exception {
		postAs(exporter, PRODUCTS, product(3, COMPLETE)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.sale.customs.hsCode").value("69120023"))
			.andExpect(jsonPath("$.data.sale.customs.description").value("Glazed clay cooking pot"))
			.andExpect(jsonPath("$.data.sale.customs.material").value("Clay"))
			.andExpect(jsonPath("$.data.sale.customs.countryOfOrigin").value("MA"))
			.andExpect(jsonPath("$.data.publishProblems", hasSize(0)));
	}

	@Test
	void itMayBeHalfFilledInAndEmptyIsNone() throws Exception {
		postAs(exporter, PRODUCTS, product(3, "{\"hsCode\":\"691200\",\"description\":\"\"}")).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.sale.customs.hsCode").value("691200"))
			.andExpect(jsonPath("$.data.publishProblems", contains(
					"Describe the product for customs, in English, to ship it abroad",
					"Give the main material, in English, to ship the product abroad")));
		postAs(exporter, PRODUCTS, product(3, "{\"hsCode\":\"\",\"description\":\" \",\"material\":\"\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.sale.customs").doesNotExist())
			.andExpect(jsonPath("$.data.publishProblems", hasSize(3)));
	}

	@Test
	void aWrongShapeIsRefused() throws Exception {
		postAs(exporter, PRODUCTS, product(3, """
				{"hsCode":"12345","description":"طاجين من الطين","material":"طين","countryOfOrigin":"Maroc"}"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['sale.customs.hsCode']").exists())
			.andExpect(jsonPath("$.error.details.fields['sale.customs.description']").exists())
			.andExpect(jsonPath("$.error.details.fields['sale.customs.material']").exists())
			.andExpect(jsonPath("$.error.details.fields['sale.customs.countryOfOrigin']").exists());
		for (String code : new String[] { "12345678901", "69AB00", "......" }) {
			postAs(exporter, PRODUCTS, product(3, "{\"hsCode\":\"" + code + "\"}")).andExpect(status().isBadRequest());
		}
	}

	@Test
	void anArtisanWhoShipsAbroadCannotPublishWithoutIt() throws Exception {
		String id = create(exporter, product(3, "null"));
		postAs(exporter, PRODUCTS + "/" + id + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_NOT_PUBLISHABLE"))
			.andExpect(jsonPath("$.error.details.problems", hasSize(3)));

		putAs(exporter, PRODUCTS + "/" + id, product(3, COMPLETE)).andExpect(status().isOk());
		postAs(exporter, PRODUCTS + "/" + id + "/publish", null).andExpect(status().isOk());
	}

	@Test
	void anArtisanWhoSellsInMoroccoOnlyIsNotAsked() throws Exception {
		User local = artisan(false);
		String id = create(local, product(3, "null"));
		getAs(local, PRODUCTS + "/" + id).andExpect(jsonPath("$.data.publishProblems", hasSize(0)));
		postAs(local, PRODUCTS + "/" + id + "/publish", null).andExpect(status().isOk());
	}

	@Test
	void aWorkshopOnlyNeedsNone() throws Exception {
		String id = create(exporter, ProductControllerTests.product("Bowl", "POTTERY_CERAMICS", "null",
				ProductControllerTests.WORKSHOP));
		postAs(exporter, PRODUCTS + "/" + id + "/publish", null).andExpect(status().isOk());
	}

	@Test
	void startingToShipAbroadLeavesTheProductOnSaleAndItsNextEditAsksForIt() throws Exception {
		User u = artisan(false);
		String id = create(u, product(3, "null"));
		postAs(u, PRODUCTS + "/" + id + "/publish", null).andExpect(status().isOk());
		shipsAbroad(u, true);

		getAs(null, "/api/public/products/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.sale.customs").doesNotExist());
		getAs(u, PRODUCTS).andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data[0].publishProblems", hasSize(3)));
		getAs(user(Role.ADMIN), "/api/admin/products/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.publishProblems", hasSize(3)));

		putAs(u, PRODUCTS + "/" + id, product(2, "null")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_NOT_PUBLISHABLE"));
		getAs(u, PRODUCTS + "/" + id).andExpect(jsonPath("$.data.sale.stock").value(3));
		putAs(u, PRODUCTS + "/" + id, product(2, COMPLETE)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.sale.stock").value(2))
			.andExpect(jsonPath("$.data.publishProblems", hasSize(0)));

		// Off the marketplace, it can be edited without.
		postAs(u, PRODUCTS + "/" + id + "/unpublish", null).andExpect(status().isOk());
		putAs(u, PRODUCTS + "/" + id, product(1, "null")).andExpect(status().isOk());
	}
}
