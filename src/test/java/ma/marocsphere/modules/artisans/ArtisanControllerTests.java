package ma.marocsphere.modules.artisans;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** {@code /api/artisan}, {@code /api/public/artisans} and {@code /api/admin/artisans} (3.2). */
class ArtisanControllerTests extends ApiTest {

	@Autowired
	ArtisanRepository artisans;

	User admin;

	@BeforeEach
	void anAdmin() {
		admin = user(Role.ADMIN);
	}

	static String profile(String craft, String city, String cooperativeJson) {
		return """
				{"craftCategory":"%s","bio":"Hand-woven rugs","city":"%s"%s,"exportEligible":true,
				 "pickupAddress":{"fullName":"Atelier","phone":"+212600000001","line1":"Derb 4","city":"%s","countryCode":"MA"}}"""
			.formatted(craft, city, cooperativeJson == null ? "" : "," + cooperativeJson, city);
	}

	ResultActions create(String email, String profileJson) throws Exception {
		return postAs(admin, "/api/admin/artisans",
				"{\"account\":%s,\"profile\":%s}".formatted(newAccount(email), profileJson));
	}

	/** An artisan created by the admin: [profile id, user id]. */
	String[] artisan(String email, String craft, String city) throws Exception {
		ResultActions r = create(email, profile(craft, city, null)).andExpect(status().isCreated());
		return new String[] { read(r, "$.data.id"), read(r, "$.data.account.userId") };
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	@Test
	void adminOpensOneArtisan() throws Exception {
		String id = artisan("one@example.test", "CARPETS", "Fes")[0];
		getAs(user(Role.ADMIN_DATA), "/api/admin/artisans/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.account.email").value("one@example.test"));
		getAs(admin, "/api/admin/artisans/not-an-id").andExpect(status().isNotFound());
	}

	@Test
	void adminCreatesAnArtisanWithANewCooperative() throws Exception {
		create("nadia@example.test", profile("CARPETS", "Fes", "\"cooperativeName\":\"  Coopérative  Al Amal \""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.cooperative.name").value("Coopérative Al Amal"))
			.andExpect(jsonPath("$.data.independent").value(false))
			.andExpect(jsonPath("$.data.exportEligible").value(true))
			.andExpect(jsonPath("$.data.pickupAddress.countryCode").value("MA"));
		// The same name, written differently, joins the same cooperative.
		create("omar@example.test", profile("CARPETS", "Fes", "\"cooperativeName\":\"cooperative al amal\""))
			.andExpect(status().isCreated());
		assertThat(mongo.getCollection("cooperatives").countDocuments()).isEqualTo(1);
	}

	@Test
	void thePickUpAddressMustBeInMorocco() throws Exception {
		create("x@example.test", profile("CARPETS", "Fes", null).replace("\"countryCode\":\"MA\"", "\"countryCode\":\"FR\""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['profile.pickupAddress.countryCode']").exists());
		assertThat(users.findByEmail("x@example.test")).isEmpty();
	}

	@Test
	void anUnknownDmcIsRefused() throws Exception {
		postAs(admin, "/api/admin/artisans", "{\"account\":%s,\"profile\":%s,\"dmcId\":\"%s\"}"
			.formatted(newAccount("d@example.test"), profile("CARPETS", "Fes", null), "0".repeat(24)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.dmcId").exists());
	}

	@Test
	void adminListsAndUpdatesArtisans() throws Exception {
		String[] a = artisan("nadia@example.test", "CARPETS", "Fes");
		artisan("omar@example.test", "POTTERY", "Safi");
		getAs(admin, "/api/admin/artisans").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(admin, "/api/admin/artisans?q=omar").andExpect(jsonPath("$.data[0].craftCategory").value("POTTERY"));
		getAs(user(Role.ADMIN_DATA), "/api/admin/artisans").andExpect(status().isOk());

		putAs(admin, "/api/admin/artisans/" + a[0],
				"{\"account\":%s,\"profile\":%s}".formatted(identity("Nadia"), profile("LEATHERWORK", "Marrakech", null)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.firstName").value("Nadia"))
			.andExpect(jsonPath("$.data.craftCategory").value("LEATHERWORK"))
			.andExpect(jsonPath("$.data.independent").value(true));
		putAs(user(Role.ADMIN_DATA), "/api/admin/artisans/" + a[0],
				"{\"account\":%s,\"profile\":%s}".formatted(identity("X"), profile("OTHER", "X", null)))
			.andExpect(status().isForbidden());
	}

	// ── Own ──────────────────────────────────────────────────────────────────

	@Test
	void theArtisanEditsTheirOwnProfile() throws Exception {
		String[] a = artisan("nadia@example.test", "CARPETS", "Fes");
		String bearer = bearerOf(a[1], Role.ARTISAN);
		call(get("/api/artisan/me"), bearer).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(a[0]))
			.andExpect(jsonPath("$.data.account.email").value("nadia@example.test"));
		call(withJson(put("/api/artisan/me"), profile("ZELLIGE", "Tetouan", null)), bearer).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.craftCategory").value("ZELLIGE"))
			.andExpect(jsonPath("$.data.city").value("Tetouan"));
		call(withJson(put("/api/artisan/me"), "{\"city\":\"Fes\"}"), bearer).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.craftCategory").exists());
	}

	static String point(double latitude, double longitude, boolean shown) {
		return "{\"latitude\":%s,\"longitude\":%s,\"directions\":\" Blue door \",\"hours\":\"\",\"shown\":%s}".formatted(latitude,
				longitude, shown);
	}

	@Test
	void theWorkshopIsOnTheMapOnlyWhileTheArtisanShowsIt() throws Exception {
		String[] a = artisan("nadia@example.test", "CARPETS", "Fes");
		String bearer = bearerOf(a[1], Role.ARTISAN);
		String mine = "/api/artisan/visit-point";
		call(get("/api/artisan/me"), bearer).andExpect(jsonPath("$.data.visitPoint").doesNotExist());

		call(withJson(put(mine), point(34.0660, -4.9716, false)), bearer).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.directions").value("Blue door"))
			.andExpect(jsonPath("$.data.hours").doesNotExist())
			.andExpect(jsonPath("$.data.shownAt").doesNotExist());
		getAs(null, "/api/public/artisans/" + a[0]).andExpect(jsonPath("$.data.visitPoint").doesNotExist());

		String agreed = read(call(withJson(put(mine), point(34.0660, -4.9716, true)), bearer), "$.data.shownAt");
		assertThat(agreed).isNotBlank();
		getAs(null, "/api/public/artisans").andExpect(jsonPath("$.data[0].visitPoint.latitude").value(34.0660))
			.andExpect(jsonPath("$.data[0].visitPoint.directions").value("Blue door"))
			.andExpect(jsonPath("$.data[0].visitPoint.shownAt").doesNotExist());

		// The profile form does not know the point: it must not erase it.
		call(withJson(put("/api/artisan/me"), profile("CARPETS", "Fes", null)), bearer).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.visitPoint.longitude").value(-4.9716));

		call(withJson(put(mine), point(34.0660, -4.9716, false)), bearer).andExpect(status().isOk());
		getAs(null, "/api/public/artisans/" + a[0]).andExpect(jsonPath("$.data.visitPoint").doesNotExist());
		call(delete(mine), bearer).andExpect(status().isOk());
		call(get("/api/artisan/me"), bearer).andExpect(jsonPath("$.data.visitPoint").doesNotExist());
	}

	@Test
	void theWorkshopMustBeInMorocco() throws Exception {
		String bearer = bearerOf(artisan("nadia@example.test", "CARPETS", "Fes")[1], Role.ARTISAN);
		// Latitude and longitude swapped.
		call(withJson(put("/api/artisan/visit-point"), point(-4.9716, 34.0660, true)), bearer)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.latitude").exists())
			.andExpect(jsonPath("$.error.details.fields.longitude").exists());
		call(withJson(put("/api/artisan/visit-point"), "{\"latitude\":34.0,\"longitude\":-5.0}"), bearer)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.shown").exists());
		putAs(user(Role.GUIDE), "/api/artisan/visit-point", point(34.0, -5.0, true)).andExpect(status().isForbidden());
	}

	/** What the apps sent before P4.3, a code nobody knows, and no choice made in the list. */
	@ParameterizedTest
	@ValueSource(strings = { "Poterie", "pottery", "GLASS", "" })
	void aCraftOutsideTheListIsRefusedEverywhere(String craft) throws Exception {
		String[] a = artisan("nadia@example.test", "CARPETS", "Fes");
		String body = profile(craft, "Fes", null);
		malformed(call(withJson(put("/api/artisan/me"), body), bearerOf(a[1], Role.ARTISAN)));
		malformed(create("x@example.test", body));
		malformed(putAs(admin, "/api/admin/artisans/" + a[0],
				"{\"account\":%s,\"profile\":%s}".formatted(identity("Nadia"), body)));
		malformed(postAs(null, "/api/auth/register", """
				{"email":"x@example.test","password":"a-good-password","firstName":"Hind","lastName":"Idrissi",
				 "role":"ARTISAN","artisan":{"craftCategory":"%s"}}""".formatted(craft)));
		assertThat(users.findByEmail("x@example.test")).isEmpty();
		assertThat(artisans.findById(a[0]).map(Artisan::getCraftCategory)).contains(Craft.CARPETS);
	}

	static void malformed(ResultActions r) throws Exception {
		r.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}

	@Test
	void everyCraftIsKeptShownAndFound() throws Exception {
		Map<Craft, String> ids = new EnumMap<>(Craft.class);
		for (Craft craft : Craft.values()) {
			ids.put(craft, artisan(craft.name().toLowerCase(Locale.ROOT) + "@example.test", craft.name(), "Fes")[0]);
		}
		for (Craft craft : Craft.values()) {
			getAs(null, "/api/public/artisans/" + ids.get(craft))
				.andExpect(jsonPath("$.data.craftCategory").value(craft.name()));
			getAs(null, "/api/public/artisans?craftCategory=" + craft)
				.andExpect(jsonPath("$.data[*].id", contains(ids.get(craft))));
		}
	}

	@Test
	void onlyArtisansReachTheArtisanArea() throws Exception {
		getAs(user(Role.CLIENT), "/api/artisan/me").andExpect(status().isForbidden());
		getAs(null, "/api/artisan/me").andExpect(status().isUnauthorized());
		postAs(user(Role.CLIENT), "/api/admin/artisans", "{}").andExpect(status().isForbidden());
	}

	// ── Public ───────────────────────────────────────────────────────────────

	@Test
	void theCityIgnoresCaseAndAccents() throws Exception {
		artisan("nadia@example.test", "POTTERY", "Fès");
		artisan("omar@example.test", "WEAVING", "Safi");

		for (String filter : new String[] { "city=fes", "city=FÈS" }) {
			getAs(null, "/api/public/artisans?" + filter).andExpect(jsonPath("$.data[*].city", contains("Fès")));
		}
		getAs(null, "/api/public/artisans?city=---").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void theFilterChoicesAreTheArtisansVisitorsCanFind() throws Exception {
		String coop = "\"cooperativeName\":\"Al Amal\"";
		create("a@example.test", profile("POTTERY", "Fès", coop)).andExpect(status().isCreated());
		create("b@example.test", profile("POTTERY", "Fès", coop)).andExpect(status().isCreated());
		create("c@example.test", profile("POTTERY", "fes", null)).andExpect(status().isCreated());
		artisan("d@example.test", "WEAVING", "Safi");
		String suspended = read(create("e@example.test", profile("LEATHERWORK", "Agadir", "\"cooperativeName\":\"Atlas\"")),
				"$.data.id");
		postAs(admin, "/api/admin/artisans/" + suspended + "/suspend", null).andExpect(status().isOk());

		ResultActions filters = getAs(null, "/api/public/artisans/filters").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cities[*].value", contains("Fès", "Safi")))
			.andExpect(jsonPath("$.data.cities[*].count", contains(3, 1)))
			.andExpect(jsonPath("$.data.crafts[*].value", contains("POTTERY", "WEAVING")))
			.andExpect(jsonPath("$.data.crafts[*].count", contains(3, 1)))
			.andExpect(jsonPath("$.data.cooperatives[*].name", contains("Al Amal")))
			.andExpect(jsonPath("$.data.cooperatives[*].count", contains(2)));
		getAs(null, "/api/public/artisans?cooperativeId=" + read(filters, "$.data.cooperatives[0].id"))
			.andExpect(jsonPath("$.meta.total").value(2));
	}

	@Test
	void thePublicListFiltersAndShowsNoPrivateData() throws Exception {
		String[] fes = artisan("nadia@example.test", "CARPETS", "Fes");
		artisan("omar@example.test", "POTTERY", "Safi");

		getAs(null, "/api/public/artisans").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/artisans?city=fes").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].id").value(fes[0]))
			.andExpect(jsonPath("$.data[0].firstName").value("Amina"))
			.andExpect(jsonPath("$.data[0].email").doesNotExist())
			.andExpect(jsonPath("$.data[0].account").doesNotExist())
			.andExpect(jsonPath("$.data[0].pickupAddress").doesNotExist());
		getAs(null, "/api/public/artisans?city=Fe").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/artisans?craftCategory=POTTERY").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(null, "/api/public/artisans?craftCategory=").andExpect(jsonPath("$.data", hasSize(2)));
		malformed(getAs(null, "/api/public/artisans?craftCategory=Poterie"));
		getAs(null, "/api/public/artisans/" + fes[0]).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.craftCategory").value("CARPETS"));
		getAs(null, "/api/public/artisans/nope").andExpect(status().isNotFound());
	}

	@Test
	void aSuspendedArtisanLeavesTheMarketplaceUntilReactivated() throws Exception {
		String[] a = artisan("nadia@example.test", "CARPETS", "Fes");
		postAs(admin, "/api/admin/artisans/" + a[0] + "/suspend", null).andExpect(status().isOk());
		assertThat(artisans.findById(a[0]).map(Artisan::isAccountEnabled)).contains(false);
		getAs(null, "/api/public/artisans").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/artisans/" + a[0]).andExpect(status().isNotFound());
		call(get("/api/artisan/me"), bearerOf(a[1], Role.ARTISAN)).andExpect(status().isUnauthorized());

		postAs(admin, "/api/admin/artisans/" + a[0] + "/reactivate", null).andExpect(status().isOk());
		getAs(null, "/api/public/artisans/" + a[0]).andExpect(status().isOk());
	}

	@Test
	void aClosedArtisanIsAnonymisedAndHidden() throws Exception {
		String[] a = artisan("nadia@example.test", "CARPETS", "Fes");
		call(withJson(put("/api/artisan/visit-point"), point(34.0660, -4.9716, true)), bearerOf(a[1], Role.ARTISAN))
			.andExpect(status().isOk());
		deleteAs(admin, "/api/admin/artisans/" + a[0]).andExpect(status().isOk());
		Artisan closed = artisans.findById(a[0]).orElseThrow();
		assertThat(closed.getBio()).isNull();
		assertThat(closed.getPickupAddress()).isNull();
		assertThat(closed.getVisitPoint()).isNull();
		assertThat(closed.isAccountEnabled()).isFalse();
		getAs(null, "/api/public/artisans/" + a[0]).andExpect(status().isNotFound());
		postAs(admin, "/api/admin/artisans/" + a[0] + "/reactivate", null).andExpect(status().isConflict());
	}

	@Test
	void aSelfRegisteredArtisanIsListed() throws Exception {
		postAs(null, "/api/auth/register", """
				{"email":"self@example.test","password":"a-good-password","firstName":"Hind","lastName":"Idrissi",
				 "role":"ARTISAN","artisan":{"craftCategory":"CARPETS","city":"Fes"}}""").andExpect(status().isCreated());
		getAs(null, "/api/public/artisans").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].firstName").value("Hind"));
	}
}
