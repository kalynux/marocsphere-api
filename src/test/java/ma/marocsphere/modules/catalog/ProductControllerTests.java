package ma.marocsphere.modules.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.catalog.repositories.ProductRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** {@code /api/artisan/products}, the marketplace and sustainability (3.3). */
class ProductControllerTests extends ApiTest {

	@Autowired
	ArtisanRepository artisans;

	@Autowired
	ArtisanService artisanService;

	@Autowired
	ProductRepository products;

	User artisan;

	String artisanId;

	@BeforeEach
	void anArtisan() {
		artisan = user(Role.ARTISAN);
		artisanId = artisans.save(new Artisan(artisan.getId(), Craft.POTTERY, "Safi", null, false)).getId();
	}

	User anotherArtisan() {
		User other = user(Role.ARTISAN);
		artisans.save(new Artisan(other.getId(), Craft.LEATHERWORK, "Fès", null, false));
		return other;
	}

	static String sale(long price, int stock) {
		return """
				{"enabled":true,"price":%d,"stock":%d,"weightGrams":800,"lengthCm":30,"widthCm":20,"heightCm":10}"""
			.formatted(price, stock);
	}

	static final String WORKSHOP = """
			{"enabled":true,"pricePerPerson":40000,"durationMinutes":120,"maxParticipants":6,"description":"Learn",
			 "meetingAddress":{"fullName":"Atelier","phone":"+212600000000","line1":"Derb 1","city":"Safi","countryCode":"MA"}}""";

	static String product(String name, String category, String sale, String workshop) {
		return """
				{"name":"%s","description":"Hand made in the medina","category":"%s","materials":[" clay "],
				 "manufacturingProcess":"Thrown on the wheel","sale":%s,"workshop":%s}"""
			.formatted(name, category, sale, workshop);
	}

	String create(User as, String json) throws Exception {
		return read(postAs(as, "/api/artisan/products", json).andExpect(status().isCreated()), "$.data.id");
	}

	/** A published product of the test artisan. */
	String published(String name, String category, String sale, String workshop) throws Exception {
		String id = create(artisan, product(name, category, sale, workshop));
		postAs(artisan, "/api/artisan/products/" + id + "/publish", null).andExpect(status().isOk());
		return id;
	}

	static final String ASSESSMENT = """
			{"materials":{"rawMaterialSource":"LOCAL","usesNaturalDyes":true,"usesOrganicMaterials":true,"localSourcingPercent":95},
			 "production":{"energySource":"SOLAR","usesRenewableEnergy":true,"recyclesWaste":true},
			 "logistics":{"packagingType":"ECO_FRIENDLY","transportDistanceKm":15,"usesLocalSuppliers":true}}""";

	// ── The artisan's own ────────────────────────────────────────────────────

	@Test
	void aNewProductIsADraftWithItsOptions() throws Exception {
		postAs(artisan, "/api/artisan/products", product("Tajine", "POTTERY_CERAMICS", sale(35_000, 3), WORKSHOP))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("DRAFT"))
			.andExpect(jsonPath("$.data.materials[0]").value("clay"))
			.andExpect(jsonPath("$.data.sale.price").value(35_000))
			.andExpect(jsonPath("$.data.sale.currency").value("MAD"))
			.andExpect(jsonPath("$.data.workshop.minNoticeHours").value(24))
			.andExpect(jsonPath("$.data.workshop.meetingAddress.city").value("Safi"))
			.andExpect(jsonPath("$.data.images", hasSize(0)))
			.andExpect(jsonPath("$.data.publishProblems", hasSize(0)));
	}

	@Test
	void anEnabledOptionMustBeComplete() throws Exception {
		postAs(artisan, "/api/artisan/products", product("Tajine", "POTTERY_CERAMICS", "{\"enabled\":true,\"price\":100}",
				"{\"enabled\":true,\"meetingAddress\":{\"fullName\":\"A\",\"phone\":\"1\",\"line1\":\"x\",\"city\":\"Paris\",\"countryCode\":\"FR\"}}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['sale.stock']").exists())
			.andExpect(jsonPath("$.error.details.fields['sale.weightGrams']").exists())
			.andExpect(jsonPath("$.error.details.fields['workshop.pricePerPerson']").exists())
			.andExpect(jsonPath("$.error.details.fields['workshop.meetingAddress.countryCode']").exists());
		// A disabled option may be half filled in.
		postAs(artisan, "/api/artisan/products", product("Tajine", "POTTERY_CERAMICS", "{\"enabled\":false,\"price\":100}",
				"null")).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.publishProblems", hasSize(1)));
		postAs(artisan, "/api/artisan/products", "{\"name\":\"\",\"category\":\"SPACESHIPS\"}")
			.andExpect(status().isBadRequest());
		postAs(artisan, "/api/artisan/products", "{\"name\":\"\"}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.name").exists())
			.andExpect(jsonPath("$.error.details.fields.category").exists());
	}

	@Test
	void publishingNeedsAnEnabledOptionAndStaysThatWay() throws Exception {
		String id = create(artisan, product("Vase", "POTTERY_CERAMICS", "{\"enabled\":false}", "null"));
		postAs(artisan, "/api/artisan/products/" + id + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_NOT_PUBLISHABLE"))
			.andExpect(jsonPath("$.error.details.problems", hasSize(1)));

		putAs(artisan, "/api/artisan/products/" + id, product("Vase", "POTTERY_CERAMICS", sale(20_000, 1), "null"))
			.andExpect(status().isOk());
		postAs(artisan, "/api/artisan/products/" + id + "/publish", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data.publishedAt").exists());
		// Switching every option off while published is refused: unpublish first.
		putAs(artisan, "/api/artisan/products/" + id, product("Vase", "POTTERY_CERAMICS", "{\"enabled\":false}", "null"))
			.andExpect(status().isConflict());
		postAs(artisan, "/api/artisan/products/" + id + "/unpublish", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("UNPUBLISHED"));
		putAs(artisan, "/api/artisan/products/" + id, product("Vase", "POTTERY_CERAMICS", "{\"enabled\":false}", "null"))
			.andExpect(status().isOk());
	}

	@Test
	void theOwnListHasDraftsAndFiltersByStatus() throws Exception {
		create(artisan, product("Draft", "TEXTILES", "null", "null"));
		published("Live", "TEXTILES", sale(1000, 1), "null");
		create(anotherArtisan(), product("Not mine", "TEXTILES", "null", "null"));
		getAs(artisan, "/api/artisan/products").andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.meta.total").value(2))
			.andExpect(jsonPath("$.data[0].name").value("Live"));
		getAs(artisan, "/api/artisan/products?status=DRAFT").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].name").value("Draft"));
	}

	@Test
	void anotherArtisansProductDoesNotExistForMe() throws Exception {
		String id = create(artisan, product("Mine", "TEXTILES", sale(1000, 1), "null"));
		User other = anotherArtisan();
		getAs(other, "/api/artisan/products/" + id).andExpect(status().isNotFound());
		putAs(other, "/api/artisan/products/" + id, product("Stolen", "TEXTILES", "null", "null"))
			.andExpect(status().isNotFound());
		postAs(other, "/api/artisan/products/" + id + "/publish", null).andExpect(status().isNotFound());
		deleteAs(other, "/api/artisan/products/" + id).andExpect(status().isNotFound());
		putAs(other, "/api/artisan/products/" + id + "/sustainability", ASSESSMENT).andExpect(status().isNotFound());
		getAs(artisan, "/api/artisan/products/" + id).andExpect(jsonPath("$.data.name").value("Mine"));
		getAs(artisan, "/api/artisan/products/nope").andExpect(status().isNotFound());
	}

	@Test
	void onlyArtisansManageProducts() throws Exception {
		getAs(null, "/api/artisan/products").andExpect(status().isUnauthorized());
		getAs(user(Role.CLIENT), "/api/artisan/products").andExpect(status().isForbidden());
		postAs(user(Role.ADMIN), "/api/artisan/products", product("X", "OTHER", "null", "null"))
			.andExpect(status().isForbidden());
		getAs(user(Role.GUIDE), "/api/artisan/sustainability/dashboard").andExpect(status().isForbidden());
	}

	@Test
	void deletingHidesTheProductEverywhere() throws Exception {
		String id = published("Gone", "JEWELRY", sale(5000, 2), "null");
		deleteAs(artisan, "/api/artisan/products/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Product deleted"));
		assertThat(products.findById(id).orElseThrow().getDeletedAt()).isNotNull();
		getAs(artisan, "/api/artisan/products/" + id).andExpect(status().isNotFound());
		getAs(artisan, "/api/artisan/products").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/products/" + id).andExpect(status().isNotFound());
	}

	// ── Marketplace ──────────────────────────────────────────────────────────

	@Test
	void onlyPublishedProductsArePublic() throws Exception {
		String live = published("Live", "TEXTILES", sale(1000, 1), WORKSHOP);
		String draft = create(artisan, product("Draft", "TEXTILES", sale(1000, 1), "null"));
		String hidden = published("Hidden", "TEXTILES", sale(1000, 1), "null");
		postAs(artisan, "/api/artisan/products/" + hidden + "/unpublish", null);

		getAs(null, "/api/public/products").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].id").value(live))
			.andExpect(jsonPath("$.data[0].artisan.id").value(artisanId))
			.andExpect(jsonPath("$.data[0].artisan.firstName").value("Test"))
			.andExpect(jsonPath("$.data[0].artisan.city").value("Safi"))
			.andExpect(jsonPath("$.data[0].sale.inStock").value(true));
		getAs(null, "/api/public/products/" + live).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").doesNotExist())
			.andExpect(jsonPath("$.data.workshop.city").value("Safi"))
			.andExpect(jsonPath("$.data.workshop.meetingAddress").doesNotExist())
			.andExpect(jsonPath("$.data.sale.weightGrams").doesNotExist());
		getAs(null, "/api/public/products/" + draft).andExpect(status().isNotFound());
		getAs(null, "/api/public/products/" + hidden).andExpect(status().isNotFound());
	}

	@Test
	void aSuspendedArtisansProductsLeaveTheMarketplace() throws Exception {
		String id = published("Live", "TEXTILES", sale(1000, 1), "null");
		User admin = user(Role.ADMIN);
		postAs(admin, "/api/admin/artisans/" + artisanId + "/suspend", null).andExpect(status().isOk());
		getAs(null, "/api/public/products").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/products/" + id).andExpect(status().isNotFound());
		getAs(null, "/api/public/artisans/" + artisanId + "/products").andExpect(status().isNotFound());

		postAs(admin, "/api/admin/artisans/" + artisanId + "/reactivate", null).andExpect(status().isOk());
		getAs(null, "/api/public/products/" + id).andExpect(status().isOk());

		deleteAs(admin, "/api/admin/artisans/" + artisanId).andExpect(status().isOk());
		getAs(null, "/api/public/products").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void theMarketplaceFiltersAndSorts() throws Exception {
		published("Rug", "CARPETS_RUGS", sale(90_000, 1), "null");
		published("Bowl", "POTTERY_CERAMICS", sale(10_000, 0), WORKSHOP);
		published("Class", "POTTERY_CERAMICS", "null", WORKSHOP);

		getAs(null, "/api/public/products?category=POTTERY_CERAMICS").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/products?offering=WORKSHOP").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/products?offering=SALE").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/products?sort=price_asc").andExpect(jsonPath("$.data[*].name", contains("Bowl", "Rug")));
		getAs(null, "/api/public/products?sort=PRICE_DESC").andExpect(jsonPath("$.data[*].name", contains("Rug", "Bowl")));
		getAs(null, "/api/public/products?offering=WORKSHOP&maxPrice=50000").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/products?sort=newest").andExpect(jsonPath("$.data[0].name").value("Class"));
		getAs(null, "/api/public/products?limit=1&page=3").andExpect(jsonPath("$.data[*].name", contains("Rug")))
			.andExpect(jsonPath("$.meta.total").value(3));
		getAs(null, "/api/public/products?sort=cheapest").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.sort").exists());
		getAs(null, "/api/public/products?category=nope").andExpect(status().isBadRequest());
		getAs(null, "/api/public/products").andExpect(jsonPath("$.data[?(@.name=='Bowl')].sale.inStock").value(false));
	}

	@Test
	void aPriceRangeReadsTheSaleOrTheWorkshopPrice() throws Exception {
		published("Rug", "CARPETS_RUGS", sale(90_000, 1), "null");
		published("Bowl", "POTTERY_CERAMICS", sale(10_000, 0), WORKSHOP);
		published("Class", "POTTERY_CERAMICS", "null", WORKSHOP);

		getAs(null, "/api/public/products?minPrice=20000")
			.andExpect(jsonPath("$.data[*].name", contains("Class", "Bowl", "Rug")));
		getAs(null, "/api/public/products?maxPrice=20000").andExpect(jsonPath("$.data[*].name", contains("Bowl")));
		// 100 MAD to buy, 400 to learn: neither is between 200 and 300.
		getAs(null, "/api/public/products?minPrice=20000&maxPrice=30000").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/products?q=class&maxPrice=50000").andExpect(jsonPath("$.data[*].name", contains("Class")));
		getAs(null, "/api/public/products?offering=SALE&maxPrice=50000")
			.andExpect(jsonPath("$.data[*].name", contains("Bowl")));
		// An option switched off keeps its price, and nobody finds the product by it.
		published("Loom", "TEXTILES", sale(25_000, 1).replace("\"enabled\":true", "\"enabled\":false"), WORKSHOP);
		getAs(null, "/api/public/products?minPrice=20000&maxPrice=30000").andExpect(jsonPath("$.data", hasSize(0)));
		// Sorted by price without an offering, everything reads the sale price.
		getAs(null, "/api/public/products?minPrice=20000&sort=price_asc")
			.andExpect(jsonPath("$.data[*].name", contains("Rug")));
	}

	@Test
	void aProductShowsItsArtisansRatingAndNoneOfItsOwn() throws Exception {
		String id = published("Bowl", "POTTERY_CERAMICS", sale(10_000, 1), "null");
		artisanService.setRating(artisanId, 4.5, 2);

		getAs(null, "/api/public/products").andExpect(jsonPath("$.data[0].artisan.ratingAverage").value(4.5))
			.andExpect(jsonPath("$.data[0].artisan.ratingCount").value(2))
			.andExpect(jsonPath("$.data[0].ratingAverage").doesNotExist())
			.andExpect(jsonPath("$.data[0].ratingCount").doesNotExist());
		getAs(null, "/api/public/products/" + id).andExpect(jsonPath("$.data.artisan.ratingAverage").value(4.5))
			.andExpect(jsonPath("$.data.artisan.ratingCount").value(2))
			.andExpect(jsonPath("$.data.ratingAverage").doesNotExist());
		getAs(artisan, "/api/artisan/products/" + id).andExpect(jsonPath("$.data.ratingAverage").doesNotExist());
		getAs(null, "/api/public/products?sort=rating").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.sort").exists());
	}

	@Test
	void textSearchFindsWholeWordsInNameAndDescription() throws Exception {
		published("Tajine vert", "POTTERY_CERAMICS", sale(1000, 1), "null");
		String rug = create(artisan, """
				{"name":"Tapis","description":"Laine teinte au henné, motifs berbères","category":"CARPETS_RUGS",
				 "sale":%s}""".formatted(sale(2000, 1)));
		postAs(artisan, "/api/artisan/products/" + rug + "/publish", null);

		getAs(null, "/api/public/products?q=tajine").andExpect(jsonPath("$.data[*].name", contains("Tajine vert")));
		getAs(null, "/api/public/products?q=henné").andExpect(jsonPath("$.data[*].id", contains(rug)));
		getAs(null, "/api/public/products?q=plastique").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/products?q=tapis&category=POTTERY_CERAMICS").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/products?q=tapis tajine&sort=price_desc")
			.andExpect(jsonPath("$.data[*].name", contains("Tapis", "Tajine vert")));
	}

	@Test
	void anArtisansPublicProductList() throws Exception {
		published("Mine", "TEXTILES", sale(1000, 1), "null");
		create(artisan, product("Draft", "TEXTILES", "null", "null"));
		User other = anotherArtisan();
		String theirs = create(other, product("Theirs", "TEXTILES", sale(1000, 1), "null"));
		postAs(other, "/api/artisan/products/" + theirs + "/publish", null);

		getAs(null, "/api/public/artisans/" + artisanId + "/products").andExpect(jsonPath("$.data[*].name", contains("Mine")));
		getAs(null, "/api/public/artisans/" + "0".repeat(24) + "/products").andExpect(status().isNotFound());
	}

	// ── Sustainability ───────────────────────────────────────────────────────

	@Test
	void theAssessmentIsScoredAndShownPublicly() throws Exception {
		String id = published("Rug", "CARPETS_RUGS", sale(1000, 1), "null");
		putAs(artisan, "/api/artisan/products/" + id + "/sustainability", ASSESSMENT).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.computed.score").value(87.3))
			.andExpect(jsonPath("$.data.computed.badge").value("MASTER_ARTISAN"))
			.andExpect(jsonPath("$.data.materials.materialSource").value("LOCAL"))
			.andExpect(jsonPath("$.data.production.productionType").value("HANDMADE"));
		getAs(null, "/api/public/products/" + id).andExpect(jsonPath("$.data.sustainability.computed.carbonFootprintKg").value(6.2));
		getAs(null, "/api/public/products").andExpect(jsonPath("$.data[0].sustainabilityBadge").value("MASTER_ARTISAN"));

		// A category with a different footprint recomputes the estimates.
		putAs(artisan, "/api/artisan/products/" + id, product("Rug", "TEXTILES", sale(1000, 1), "null"))
			.andExpect(jsonPath("$.data.sustainability.computed.carbonFootprintKg").value(7.3));
	}

	@Test
	void theAssessmentIsValidated() throws Exception {
		String id = create(artisan, product("Rug", "CARPETS_RUGS", "null", "null"));
		putAs(artisan, "/api/artisan/products/" + id + "/sustainability",
				"{\"materials\":{\"localSourcingPercent\":150},\"production\":{},\"logistics\":{}}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['materials.rawMaterialSource']").exists())
			.andExpect(jsonPath("$.error.details.fields['materials.localSourcingPercent']").exists())
			.andExpect(jsonPath("$.error.details.fields['production.energySource']").exists())
			.andExpect(jsonPath("$.error.details.fields['logistics.packagingType']").exists());
		putAs(artisan, "/api/artisan/products/" + id + "/sustainability", ASSESSMENT.replace("SOLAR", "NUCLEAR"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}

	@Test
	void theArtisanTotalsComeFromTheirProducts() throws Exception {
		List<String> ids = new ArrayList<>();
		for (String name : List.of("A", "B", "C")) {
			ids.add(published(name, "CARPETS_RUGS", sale(1000, 1), "null"));
		}
		putAs(artisan, "/api/artisan/products/" + ids.get(0) + "/sustainability", ASSESSMENT).andExpect(status().isOk());
		putAs(artisan, "/api/artisan/products/" + ids.get(1) + "/sustainability", """
				{"materials":{"rawMaterialSource":"INTERNATIONAL"},"production":{"energySource":"FOSSIL"},
				 "logistics":{"packagingType":"PLASTIC_HEAVY"}}""").andExpect(status().isOk());

		getAs(null, "/api/public/artisans/" + artisanId + "/sustainability").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.productsAssessed").value(2))
			.andExpect(jsonPath("$.data.averageScore").value(44.7))
			.andExpect(jsonPath("$.data.overallBadge").value("SILVER"))
			.andExpect(jsonPath("$.data.ecoInnovationCount").value(1))
			.andExpect(jsonPath("$.data.ecoFriendlyProducts").value(1));
		getAs(artisan, "/api/artisan/sustainability/dashboard").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalProducts").value(3))
			.andExpect(jsonPath("$.data.summary.productsAssessed").value(2))
			.andExpect(jsonPath("$.data.badgeCounts.MASTER_ARTISAN").value(1))
			.andExpect(jsonPath("$.data.badgeCounts.NONE").value(1))
			.andExpect(jsonPath("$.data.badgeCounts.GOLD").value(0));

		// The public totals count what a visitor can see; the dashboard counts drafts and the unpublished too.
		postAs(artisan, "/api/artisan/products/" + ids.get(0) + "/unpublish", null).andExpect(status().isOk());
		getAs(null, "/api/public/artisans/" + artisanId + "/sustainability")
			.andExpect(jsonPath("$.data.productsAssessed").value(1))
			.andExpect(jsonPath("$.data.overallBadge").value("NONE"));
		getAs(artisan, "/api/artisan/sustainability/dashboard")
			.andExpect(jsonPath("$.data.summary.productsAssessed").value(2));

		deleteAs(artisan, "/api/artisan/products/" + ids.get(0));
		getAs(artisan, "/api/artisan/sustainability/dashboard")
			.andExpect(jsonPath("$.data.totalProducts").value(2))
			.andExpect(jsonPath("$.data.summary.productsAssessed").value(1))
			.andExpect(jsonPath("$.data.summary.overallBadge").value("NONE"));
	}

	@Test
	void anArtisanWithNothingAssessedHasZeroTotals() throws Exception {
		getAs(null, "/api/public/artisans/" + artisanId + "/sustainability").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.productsAssessed").value(0))
			.andExpect(jsonPath("$.data.overallBadge").value("NONE"));
		getAs(null, "/api/public/artisans/nope/sustainability").andExpect(status().isNotFound());
	}

	@Test
	void theIndexesExist() {
		List<String> names = mongo.getCollection("products").listIndexes().map(d -> d.getString("name"))
			.into(new ArrayList<>());
		assertThat(names).contains("artisan_own", "public_newest", "public_category", "text_name_description");
	}
}
