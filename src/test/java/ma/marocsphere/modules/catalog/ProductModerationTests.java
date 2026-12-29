package ma.marocsphere.modules.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.SimultaneousSaves;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** Staff see every product, hide one with a reason and show it again (launch plan P1.9, D-80). */
class ProductModerationTests extends BookingApiTest {

	static final String REASON = "Les photos montrent un autre produit.";

	@Autowired
	ConfigurableApplicationContext context;

	User admin;

	@BeforeEach
	void aModerator() {
		admin = user(Role.ADMIN);
	}

	ResultActions hide(User as, String id, String reason) throws Exception {
		return postAs(as, "/api/admin/products/" + id + "/hide", "{\"reason\":\"%s\"}".formatted(reason));
	}

	ResultActions unhide(User as, String id) throws Exception {
		return postAs(as, "/api/admin/products/" + id + "/unhide", null);
	}

	@Test
	void aHiddenProductLeavesTheMarketplaceAndReturnsWhenShownAgain() throws Exception {
		getAs(null, "/api/public/products/" + productId).andExpect(status().isOk());

		hide(admin, productId, "  " + REASON + " ").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data.hiddenAt").exists())
			.andExpect(jsonPath("$.data.hiddenBy").value(admin.getId()))
			.andExpect(jsonPath("$.data.status").value("PUBLISHED"))
			.andExpect(jsonPath("$.data.onMarketplace").value(false));
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());

		unhide(admin, productId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenAt").doesNotExist())
			.andExpect(jsonPath("$.data.hiddenReason").doesNotExist())
			.andExpect(jsonPath("$.data.hiddenBy").doesNotExist())
			.andExpect(jsonPath("$.data.onMarketplace").value(true));
		getAs(null, "/api/public/products/" + productId).andExpect(status().isOk());
	}

	String artisanId() {
		return artisans.findByUserId(artisan.getId()).orElseThrow().getId();
	}

	String draft(String ofArtisan, String name, ProductCategory category) {
		Product p = new Product(ofArtisan);
		p.setName(name);
		p.setCategory(category);
		return products.save(p).getId();
	}

	static String form(String name) {
		return """
				{"name":"%s","description":"Corrected","category":"POTTERY_CERAMICS","sale":null,"workshop":
				 {"enabled":true,"pricePerPerson":25000,"durationMinutes":120,"maxParticipants":4,"meetingAddress":
				  {"fullName":"Atelier","phone":"+212600000000","line1":"Derb 1","city":"Safi","countryCode":"MA"}}}"""
			.formatted(name);
	}

	// ── Who may ──────────────────────────────────────────────────────────────

	@Test
	void supportAndTheDataTeamSeeAdminsModerate() throws Exception {
		String one = "/api/admin/products/" + productId;
		for (Role role : List.of(Role.SUPPORT, Role.ADMIN_DATA)) {
			User staff = user(role);
			getAs(staff, "/api/admin/products").andExpect(status().isOk());
			getAs(staff, one).andExpect(status().isOk());
			hide(staff, productId, REASON).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.details.permission").value("CATALOG_MODERATE"));
			unhide(staff, productId).andExpect(status().isForbidden());
		}
		for (User outsider : List.of(client, artisan, guide)) {
			getAs(outsider, "/api/admin/products").andExpect(status().isForbidden());
			getAs(outsider, one).andExpect(status().isForbidden());
			hide(outsider, productId, REASON).andExpect(status().isForbidden());
			unhide(outsider, productId).andExpect(status().isForbidden());
		}
		getAs(null, "/api/admin/products").andExpect(status().isUnauthorized());
		getAs(null, one).andExpect(status().isUnauthorized());
		hide(null, productId, REASON).andExpect(status().isUnauthorized());
		unhide(null, productId).andExpect(status().isUnauthorized());
		getAs(null, "/api/public/products/" + productId).andExpect(status().isOk());
	}

	@Test
	void aSupportAgentGrantedThePermissionModerates() throws Exception {
		User support = user(Role.SUPPORT);
		support.setPermissionGrants(List.of("CATALOG_MODERATE"));
		users.save(support);
		hide(support, productId, REASON).andExpect(status().isOk());
	}

	// ── The staff list and view ──────────────────────────────────────────────

	@Test
	void theListFiltersEveryProductThatIsNotDeleted() throws Exception {
		User tanner = user(Role.ARTISAN);
		String tannerId = artisans.save(new Artisan(tanner.getId(), Craft.LEATHERWORK, "Fès", null, false)).getId();
		String bag = draft(tannerId, "Sac (cuir) d'ÉTÉ", ProductCategory.LEATHERWORK);
		String gone = draft(tannerId, "Gone", ProductCategory.LEATHERWORK);
		deleteAs(tanner, "/api/artisan/products/" + gone).andExpect(status().isOk());
		hide(admin, productId, REASON).andExpect(status().isOk());

		getAs(admin, "/api/admin/products").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(2))
			.andExpect(jsonPath("$.data[*].id", contains(bag, productId)))
			.andExpect(jsonPath("$.data[0].status").value("DRAFT"))
			.andExpect(jsonPath("$.data[0].artisan.id").value(tannerId))
			.andExpect(jsonPath("$.data[1].hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data[1].onMarketplace").value(false));
		Map<String, String> found = Map.of("status=DRAFT", bag, "status=PUBLISHED", productId, "artisanId=" + tannerId, bag,
				"category=LEATHERWORK", bag, "hidden=true", productId, "hidden=false", bag, "q=tajine", productId, "q=(CUIR)",
				bag, "q=été", bag, "status=DRAFT&hidden=false&category=LEATHERWORK&q=sac&artisanId=" + tannerId, bag);
		for (Map.Entry<String, String> e : found.entrySet()) {
			getAs(admin, "/api/admin/products?" + e.getKey()).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].id", contains(e.getValue())))
				.andExpect(jsonPath("$.meta.total").value(1));
		}
		getAs(admin, "/api/admin/products?limit=1&page=2").andExpect(jsonPath("$.data[*].id", contains(productId)));
		getAs(admin, "/api/admin/products?artisanId=nope").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.artisanId").exists());
		getAs(admin, "/api/admin/products?status=GONE").andExpect(status().isBadRequest());
	}

	@Test
	void staffOpenADeletedProductButCannotModerateIt() throws Exception {
		deleteAs(artisan, "/api/artisan/products/" + productId).andExpect(status().isOk());
		getAs(admin, "/api/admin/products/" + productId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.deletedAt").exists())
			.andExpect(jsonPath("$.data.workshop.meetingAddress.line1").value("12 rue des potiers"))
			.andExpect(jsonPath("$.data.artisan.id").value(artisanId()));
		hide(admin, productId, REASON).andExpect(status().isConflict());
		unhide(admin, productId).andExpect(status().isConflict());
		getAs(admin, "/api/admin/products/nope").andExpect(status().isNotFound());
		hide(admin, "5eed00000000000000000000", REASON).andExpect(status().isNotFound());
	}

	@Test
	void aReasonIsNeededAndCanBeCorrected() throws Exception {
		hide(admin, productId, "   ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		hide(admin, productId, "x".repeat(501)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.reason").exists());
		getAs(null, "/api/public/products/" + productId).andExpect(status().isOk());

		String since = read(hide(admin, productId, REASON), "$.data.hiddenAt");
		User other = user(Role.ADMIN);
		hide(other, productId, "Prix trompeur.").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value("Prix trompeur."))
			.andExpect(jsonPath("$.data.hiddenBy").value(other.getId()));
		String stillSince = read(getAs(admin, "/api/admin/products/" + productId), "$.data.hiddenAt");
		assertThat(java.time.Instant.parse(stillSince)).isCloseTo(java.time.Instant.parse(since),
				new org.assertj.core.data.TemporalUnitWithinOffset(1, java.time.temporal.ChronoUnit.MILLIS));
	}

	// ── The artisan ──────────────────────────────────────────────────────────

	@Test
	void theArtisanReadsWhyAndCannotPublishUntilItIsShownAgain() throws Exception {
		hide(admin, productId, REASON).andExpect(status().isOk());
		String own = "/api/artisan/products/" + productId;
		getAs(artisan, own).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data.hiddenAt").exists())
			.andExpect(jsonPath("$.data.hiddenBy").doesNotExist());
		getAs(artisan, "/api/artisan/products").andExpect(jsonPath("$.data[0].hiddenReason").value(REASON));

		putAs(artisan, own, form("Tajine, corrected")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON));
		postAs(artisan, own + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_HIDDEN"));
		postAs(artisan, own + "/unpublish", null).andExpect(status().isOk());
		postAs(artisan, own + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_HIDDEN"));
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());

		// Shown again as the artisan left it: unpublished, theirs to publish.
		unhide(admin, productId).andExpect(status().isOk()).andExpect(jsonPath("$.data.onMarketplace").value(false));
		postAs(artisan, own + "/publish", null).andExpect(status().isOk());
		getAs(null, "/api/public/products/" + productId).andExpect(jsonPath("$.data.name").value("Tajine, corrected"));
	}

	@Test
	void aDraftCanBeHiddenAndAHiddenProductDeleted() throws Exception {
		String id = draft(artisanId(), "Draft", ProductCategory.TEXTILES);
		hide(admin, id, REASON).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DRAFT"));
		putAs(artisan, "/api/artisan/products/" + id, form("Draft")).andExpect(status().isOk());
		postAs(artisan, "/api/artisan/products/" + id + "/publish", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PRODUCT_HIDDEN"));

		deleteAs(artisan, "/api/artisan/products/" + id).andExpect(status().isOk());
		getAs(admin, "/api/admin/products/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.hiddenReason").value(REASON));
	}

	@Test
	void anEditSavedAtTheSameMomentNeverUndoesTheHide() throws Exception {
		List<ResultActions> answers = SimultaneousSaves.run(context, Product.class,
				List.of(() -> hide(admin, productId, REASON),
						() -> putAs(artisan, "/api/artisan/products/" + productId, form("Edited"))));
		List<Integer> codes = answers.stream().map(a -> a.andReturn().getResponse().getStatus()).toList();
		assertThat(codes).containsExactlyInAnyOrder(200, 409);
		if (codes.getFirst() == 409) {
			hide(admin, productId, REASON).andExpect(status().isOk());
		}
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());
	}

	@Test
	void ofTwoStaffHidingAtTheSameMomentOneWins() throws Exception {
		User other = user(Role.ADMIN);
		List<ResultActions> answers = SimultaneousSaves.run(context, Product.class,
				List.of(() -> hide(admin, productId, REASON), () -> hide(other, productId, "Prix trompeur.")));
		List<Integer> codes = answers.stream().map(a -> a.andReturn().getResponse().getStatus()).toList();
		assertThat(codes).containsExactlyInAnyOrder(200, 409);
		boolean first = codes.getFirst() == 200;
		getAs(admin, "/api/admin/products/" + productId)
			.andExpect(jsonPath("$.data.hiddenReason").value(first ? REASON : "Prix trompeur."))
			.andExpect(jsonPath("$.data.hiddenBy").value(first ? admin.getId() : other.getId()));
		// The one that lost told nobody.
		getAs(artisan, "/api/account/notifications").andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void publishingAtTheSameMomentNeverUndoesTheHide() throws Exception {
		String own = "/api/artisan/products/" + productId;
		postAs(artisan, own + "/unpublish", null).andExpect(status().isOk());
		List<ResultActions> answers = SimultaneousSaves.run(context, Product.class,
				List.of(() -> hide(admin, productId, REASON), () -> postAs(artisan, own + "/publish", null)));
		List<Integer> codes = answers.stream().map(a -> a.andReturn().getResponse().getStatus()).toList();
		assertThat(codes).containsExactlyInAnyOrder(200, 409);
		if (codes.getFirst() == 409) {
			hide(admin, productId, REASON).andExpect(status().isOk());
		}
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());
	}

	@Test
	void editingTheImagesOrTheSustainabilityKeepsItHidden() throws Exception {
		hide(admin, productId, REASON).andExpect(status().isOk());
		String own = "/api/artisan/products/" + productId;
		call(multipart(own + "/images").file(new MockMultipartFile("file", "a.png", "image/png", ProductImageTests.PNG)),
				artisan).andExpect(status().isCreated());
		putAs(artisan, own + "/sustainability", ProductControllerTests.ASSESSMENT).andExpect(status().isOk());
		getAs(admin, "/api/admin/products/" + productId).andExpect(jsonPath("$.data.hiddenReason").value(REASON))
			.andExpect(jsonPath("$.data.images", hasSize(1)));
		getAs(null, "/api/public/products/" + productId).andExpect(status().isNotFound());
	}

	// ── Everything that reads the marketplace ────────────────────────────────

	@Test
	void aHiddenProductIsGoneFromEverythingAVisitorReads() throws Exception {
		Product p = products.findById(productId).orElseThrow();
		p.setCategory(ProductCategory.POTTERY_CERAMICS);
		p.setDescription("Terre de Safi");
		p.setSale(new SaleOption(true, 10_000L, "MAD", 5, 800, 30, 20, 10, null));
		products.save(p);
		putAs(artisan, "/api/artisan/products/" + productId + "/sustainability", ProductControllerTests.ASSESSMENT)
			.andExpect(status().isOk());
		putAs(client, "/api/client/cart/items/" + productId, "{\"quantity\":1}").andExpect(status().isOk());
		postAs(client, "/api/client/favorites", "{\"itemType\":\"PRODUCT\",\"itemId\":\"" + productId + "\"}")
			.andExpect(status().isCreated());
		String sustainability = "/api/public/artisans/" + artisanId() + "/sustainability";
		getAs(null, sustainability).andExpect(jsonPath("$.data.productsAssessed").value(1));
		getAs(null, "/api/public/products?q=Safi").andExpect(jsonPath("$.data", hasSize(1)));

		hide(admin, productId, REASON).andExpect(status().isOk());

		getAs(null, "/api/public/products").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/products?q=Safi").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/artisans/" + artisanId() + "/products").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, sustainability).andExpect(jsonPath("$.data.productsAssessed").value(0));
		getAs(null, "/api/public/offerings/WORKSHOP/" + productId + "/slots?from=" + day + "&to=" + day)
			.andExpect(status().isNotFound());
		getAs(client, "/api/client/favorites").andExpect(jsonPath("$.data[0].available").value(false));
		putAs(client, "/api/client/cart/items/" + productId, "{\"quantity\":2}").andExpect(status().isNotFound());
		getAs(client, "/api/client/cart")
			.andExpect(jsonPath("$.data.groups[0].lines[0].status").value("UNAVAILABLE"))
			.andExpect(jsonPath("$.data.groups[0].lines[0].unitPrice").doesNotExist())
			.andExpect(jsonPath("$.data.itemsSubtotal").value(0));
		postAs(client, "/api/client/cart/merge", "{\"items\":[{\"productId\":\"" + productId + "\",\"quantity\":1}]}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.adjustments[0].reason").value("PRODUCT_UNAVAILABLE"));
		book(client, "WORKSHOP", productId, at("09:00"), 1, null).andExpect(status().isNotFound());
		getAs(admin, "/api/admin/stats").andExpect(jsonPath("$.data.marketplace.productsPublished").value(0))
			.andExpect(jsonPath("$.data.breakdowns.productCategories", hasSize(0)));
		// The artisan's own totals still count it.
		getAs(artisan, "/api/artisan/sustainability/dashboard").andExpect(jsonPath("$.data.totalProducts").value(1));
	}

	@Test
	void bookingsAndPaymentsAlreadyStartedGoOn() throws Exception {
		String confirmed = confirmedWorkshop();
		ResultActions started = book(client, "WORKSHOP", productId, at("13:00"), 1, null).andExpect(status().isCreated());
		String startedId = read(started, "$.data.reservation.id");

		hide(admin, productId, REASON).andExpect(status().isOk());

		pay(read(started, "$.data.payment.clientSecret"), "SUCCEEDED").andExpect(status().isOk());
		postAs(artisan, "/api/artisan/reservations/" + startedId + "/accept", null).andExpect(status().isOk());
		for (String id : List.of(confirmed, startedId)) {
			getAs(client, "/api/client/reservations/" + id).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("CONFIRMED"));
		}
	}

	// ── Told and recorded ────────────────────────────────────────────────────

	@Test
	void theArtisanIsToldOncePerDecision() throws Exception {
		hide(admin, productId, REASON).andExpect(status().isOk());
		hide(admin, productId, REASON).andExpect(status().isOk());
		getAs(artisan, "/api/account/notifications").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].kind").value("PROVIDER_LISTING_HIDDEN"))
			.andExpect(jsonPath("$.data[0].category").value("SYSTEM"))
			.andExpect(jsonPath("$.data[0].data.listingType").value("PRODUCT"))
			.andExpect(jsonPath("$.data[0].data.listingId").value(productId))
			.andExpect(jsonPath("$.data[0].data.title").value("Tajine workshop"))
			.andExpect(jsonPath("$.data[0].data.reason").value(REASON))
			.andExpect(jsonPath("$.data[0].refType").value("PRODUCT"))
			.andExpect(jsonPath("$.data[0].refId").value(productId));

		unhide(admin, productId).andExpect(status().isOk());
		unhide(admin, productId).andExpect(status().isOk());
		getAs(artisan, "/api/account/notifications").andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].kind").value("PROVIDER_LISTING_SHOWN"))
			.andExpect(jsonPath("$.data[0].data.reason").doesNotExist());
	}

	@Test
	void theAuditLogSaysWhatAndWhy() throws Exception {
		hide(admin, productId, REASON).andExpect(status().isOk());
		getAs(user(Role.SUPER_ADMIN), "/api/admin/audit?targetId=" + productId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].route").value("/api/admin/products/{id}/hide"))
			.andExpect(jsonPath("$.data[0].permissions[0]").value("CATALOG_MODERATE"))
			.andExpect(jsonPath("$.data[0].details.product.name").value("Tajine workshop"))
			.andExpect(jsonPath("$.data[0].details.product.reason").value(REASON));
	}
}
