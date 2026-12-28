package ma.marocsphere.modules.guides;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** {@code /api/guide}, {@code /api/public/guides} and {@code /api/admin/guides} (3.2). */
class GuideControllerTests extends ApiTest {

	User admin;

	@BeforeEach
	void anAdmin() {
		admin = user(Role.ADMIN);
	}

	static String profile(String city, String license, boolean available) {
		return """
				{"bio":"Medina walks","city":"%s","languages":["fr","en"],"specialties":[" History "],
				 "yearsOfExperience":7,"licenseNumber":%s,"available":%s}"""
			.formatted(city, license == null ? "null" : "\"" + license + "\"", available);
	}

	ResultActions create(String email, String profileJson, String certification) throws Exception {
		return postAs(admin, "/api/admin/guides", "{\"account\":%s,\"profile\":%s%s}".formatted(newAccount(email),
				profileJson, certification == null ? "" : ",\"certificationStatus\":\"" + certification + "\""));
	}

	/** A listed guide: [profile id, bearer]. */
	String[] listedGuide(String email, String city) throws Exception {
		ResultActions r = create(email, profile(city, "L-1", true), "CERTIFIED").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.listed").value(true));
		putAs(admin, "/api/admin/accounts/" + read(r, "$.data.account.userId") + "/email-verified", null)
			.andExpect(status().isOk());
		return new String[] { read(r, "$.data.id"), bearerOf(read(r, "$.data.account.userId"), Role.GUIDE) };
	}

	@Test
	void adminOpensOneGuide() throws Exception {
		String id = listedGuide("one@example.test", "Fes")[0];
		getAs(user(Role.SUPPORT), "/api/admin/guides/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.certificationStatus").value("CERTIFIED"));
		getAs(admin, "/api/admin/guides/000000000000000000000000").andExpect(status().isNotFound());
	}

		static String update(String profileJson, String certification) {
		return "{\"account\":%s,\"profile\":%s,\"certificationStatus\":\"%s\"}".formatted(identity("Youssef"),
				profileJson, certification);
	}

	static String tour(boolean enabled, Long price, int min, int max) {
		return "{\"enabled\":%s,\"pricePerHour\":%s,\"minHours\":%d,\"maxHours\":%d,\"minNoticeHours\":24}"
			.formatted(enabled, price, min, max);
	}

	// ── Certification and availability ───────────────────────────────────────

	@Test
	void aNewGuideIsPendingAndCannotBeAvailable() throws Exception {
		create("g@example.test", profile("Fes", null, false), null).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.certificationStatus").value("PENDING"))
			.andExpect(jsonPath("$.data.listed").value(false))
			.andExpect(jsonPath("$.data.specialties[0]").value("History"));
		create("h@example.test", profile("Fes", null, true), null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("GUIDE_NOT_CERTIFIED"));
	}

	@Test
	void anUncertifiedGuideCannotMakeThemselvesAvailable() throws Exception {
		String userId = read(create("g@example.test", profile("Fes", null, false), null), "$.data.account.userId");
		call(withJson(put("/api/guide/me"), profile("Fes", "L-9", true)), bearerOf(userId, Role.GUIDE))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("GUIDE_NOT_CERTIFIED"));
	}

	@Test
	void aNewLicenceSendsACertifiedGuideBackToPending() throws Exception {
		String[] g = listedGuide("g@example.test", "Fes");
		// Same licence: stays certified and available.
		call(withJson(put("/api/guide/me"), profile("Meknes", "L-1", true)), g[1]).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.certificationStatus").value("CERTIFIED"))
			.andExpect(jsonPath("$.data.listed").value(true));
		// New licence: back to PENDING and off the marketplace, without an error.
		call(withJson(put("/api/guide/me"), profile("Meknes", "L-2", true)), g[1]).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.certificationStatus").value("PENDING"))
			.andExpect(jsonPath("$.data.available").value(false))
			.andExpect(jsonPath("$.data.listed").value(false));
		getAs(null, "/api/public/guides").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void anAdminCertifiesAndChangesTheLicenceAtOnce() throws Exception {
		String id = read(create("g@example.test", profile("Fes", "L-1", false), null), "$.data.id");
		putAs(admin, "/api/admin/guides/" + id, update(profile("Fes", "L-2", true), "CERTIFIED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.certificationStatus").value("CERTIFIED"))
			.andExpect(jsonPath("$.data.licenseNumber").value("L-2"))
			.andExpect(jsonPath("$.data.listed").value(true));
		// Rejecting while available is refused; rejecting with available false hides the guide.
		putAs(admin, "/api/admin/guides/" + id, update(profile("Fes", "L-2", true), "REJECTED"))
			.andExpect(status().isConflict());
		putAs(admin, "/api/admin/guides/" + id, update(profile("Fes", "L-2", false), "REJECTED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.listed").value(false));
		putAs(admin, "/api/admin/guides/" + id, "{\"account\":%s,\"profile\":%s}".formatted(identity("Y"),
				profile("Fes", null, false)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.certificationStatus").exists());
	}

	@Test
	void onlyAdminsCertify() throws Exception {
		String id = read(create("g@example.test", profile("Fes", null, false), null), "$.data.id");
		putAs(user(Role.ADMIN_DATA), "/api/admin/guides/" + id, update(profile("Fes", null, false), "CERTIFIED"))
			.andExpect(status().isForbidden());
		putAs(user(Role.GUIDE), "/api/admin/guides/" + id, update(profile("Fes", null, false), "CERTIFIED"))
			.andExpect(status().isForbidden());
		getAs(user(Role.ADMIN_DATA), "/api/admin/guides").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)));

		// SUPPORT edits a guide but leaves the certification alone, unless granted GUIDES_CERTIFY (D-64)
		User support = user(Role.SUPPORT);
		putAs(support, "/api/admin/guides/" + id, update(profile("Rabat", null, false), "PENDING"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.city").value("Rabat"));
		putAs(support, "/api/admin/guides/" + id, update(profile("Rabat", null, false), "CERTIFIED"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("GUIDES_CERTIFY"));
		users.save(withGrant(support, "GUIDES_CERTIFY"));
		putAs(support, "/api/admin/guides/" + id, update(profile("Rabat", null, false), "CERTIFIED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.certificationStatus").value("CERTIFIED"));
	}

	static User withGrant(User user, String permission) {
		user.setPermissionGrants(java.util.List.of(permission));
		return user;
	}

	// ── Private tour ─────────────────────────────────────────────────────────

	@Test
	void theGuideSetsUpAPrivateTour() throws Exception {
		String[] g = listedGuide("g@example.test", "Fes");
		call(withJson(put("/api/guide/private-tour"), tour(true, 25_000L, 2, 6)), g[1]).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.pricePerHour").value(25_000))
			.andExpect(jsonPath("$.data.currency").value("MAD"));
		call(get("/api/guide/private-tour"), g[1]).andExpect(jsonPath("$.data.enabled").value(true));
		getAs(null, "/api/public/guides/" + g[0]).andExpect(jsonPath("$.data.privateTour.pricePerHour").value(25_000))
			.andExpect(jsonPath("$.data.privateTour.minHours").value(2));

		call(withJson(put("/api/guide/private-tour"), tour(false, 25_000L, 2, 6)), g[1]).andExpect(status().isOk());
		getAs(null, "/api/public/guides/" + g[0]).andExpect(jsonPath("$.data.privateTour").doesNotExist());
	}

	@Test
	void theMeetingPointIsOnTheMapOnlyWhileTheGuideShowsIt() throws Exception {
		String[] g = listedGuide("g@example.test", "Fes");
		String point = "{\"latitude\":34.0617,\"longitude\":-4.984,\"directions\":\"By the blue gate\",\"hours\":null,\"shown\":%s}";
		call(withJson(put("/api/guide/visit-point"), point.formatted(true)), g[1]).andExpect(status().isOk());
		getAs(null, "/api/public/guides/" + g[0]).andExpect(jsonPath("$.data.visitPoint.latitude").value(34.0617))
			.andExpect(jsonPath("$.data.visitPoint.directions").value("By the blue gate"));
		call(withJson(put("/api/guide/visit-point"), point.formatted(false)), g[1]).andExpect(status().isOk());
		getAs(null, "/api/public/guides/" + g[0]).andExpect(jsonPath("$.data.visitPoint").doesNotExist());
		call(get("/api/guide/me"), g[1]).andExpect(jsonPath("$.data.visitPoint.latitude").value(34.0617));
		call(delete("/api/guide/visit-point"), g[1]).andExpect(status().isOk());
		call(get("/api/guide/me"), g[1]).andExpect(jsonPath("$.data.visitPoint").doesNotExist());
	}

	@Test
	void thePrivateTourIsSwitchedOnOnceTheAddressIsConfirmed() throws Exception {
		ResultActions r = create("g@example.test", profile("Fes", "L-1", true), "CERTIFIED").andExpect(status().isCreated());
		String userId = read(r, "$.data.account.userId");
		String guide = bearerOf(userId, Role.GUIDE);
		call(withJson(put("/api/guide/private-tour"), tour(false, 25_000L, 2, 6)), guide).andExpect(status().isOk());
		call(withJson(put("/api/guide/private-tour"), tour(true, 25_000L, 2, 6)), guide).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("EMAIL_NOT_VERIFIED"));
		call(get("/api/guide/private-tour"), guide).andExpect(jsonPath("$.data.enabled").value(false));
		putAs(admin, "/api/admin/accounts/" + userId + "/email-verified", null).andExpect(status().isOk());
		call(withJson(put("/api/guide/private-tour"), tour(true, 25_000L, 2, 6)), guide).andExpect(status().isOk());

		User moved = users.findById(userId).orElseThrow();
		moved.setEmailVerifiedAt(null);
		users.save(moved);
		call(withJson(put("/api/guide/private-tour"), tour(true, 30_000L, 2, 6)), guide)
			.andExpect(status().isOk());
	}

	@Test
	void thePrivateTourIsValidated() throws Exception {
		String[] g = listedGuide("g@example.test", "Fes");
		call(withJson(put("/api/guide/private-tour"), tour(true, null, 2, 6)), g[1]).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.pricePerHour").exists());
		call(withJson(put("/api/guide/private-tour"), tour(true, 25_000L, 6, 2)), g[1]).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.maxHours").exists());
		call(withJson(put("/api/guide/private-tour"), tour(true, 50L, 1, 13)), g[1]).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.pricePerHour").exists())
			.andExpect(jsonPath("$.error.details.fields.maxHours").exists());
		getAs(user(Role.ARTISAN), "/api/guide/private-tour").andExpect(status().isForbidden());
	}

	// ── Public ───────────────────────────────────────────────────────────────

	@Test
	void onlyListedGuidesArePublicAndFiltersApply() throws Exception {
		String[] fes = listedGuide("g@example.test", "Fes");
		listedGuide("h@example.test", "Marrakech");
		String pending = read(create("p@example.test", profile("Fes", null, false), null), "$.data.id");

		getAs(null, "/api/public/guides").andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].licenseNumber").doesNotExist())
			.andExpect(jsonPath("$.data[0].email").doesNotExist());
		getAs(null, "/api/public/guides?city=FES").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].id").value(fes[0]));
		getAs(null, "/api/public/guides?language=en").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/guides?language=ar").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(null, "/api/public/guides/" + pending).andExpect(status().isNotFound());
	}

	@Test
	void theFilterChoicesAreTheListedGuides() throws Exception {
		listedGuide("g@example.test", "Fès");
		listedGuide("h@example.test", "Fès");
		listedGuide("i@example.test", "fes");
		// The same language twice is one guide who speaks it.
		create("d@example.test", profile("Fès", "L-2", true).replace("[\"fr\",\"en\"]", "[\"fr\",\"fr\"]"), "CERTIFIED")
			.andExpect(status().isCreated());
		// Not shown to visitors: not certified, not available, suspended.
		create("p@example.test", profile("Agadir", null, false), null).andExpect(status().isCreated());
		create("u@example.test", profile("Ifrane", "L-3", false), "CERTIFIED").andExpect(status().isCreated());
		postAs(admin, "/api/admin/guides/" + listedGuide("s@example.test", "Safi")[0] + "/suspend",
				"{\"reason\":\"Complaint\"}").andExpect(status().isOk());

		getAs(null, "/api/public/guides/filters").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cities[*].value", contains("Fès")))
			.andExpect(jsonPath("$.data.cities[*].count", contains(4)))
			.andExpect(jsonPath("$.data.languages[*].value", contains("en", "fr")))
			.andExpect(jsonPath("$.data.languages[*].count", contains(3, 4)));
		getAs(null, "/api/public/guides?city=Fes").andExpect(jsonPath("$.meta.total").value(4));
		getAs(null, "/api/public/guides?language=fr").andExpect(jsonPath("$.meta.total").value(4));
	}

	@Test
	void suspendingAGuideHidesThemAndReactivatingShowsThemAgain() throws Exception {
		String[] g = listedGuide("g@example.test", "Fes");
		postAs(admin, "/api/admin/guides/" + g[0] + "/suspend", "{\"reason\":\"Complaint\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.listed").value(false));
		getAs(null, "/api/public/guides/" + g[0]).andExpect(status().isNotFound());
		postAs(admin, "/api/admin/guides/" + g[0] + "/reactivate", null).andExpect(status().isOk());
		getAs(null, "/api/public/guides/" + g[0]).andExpect(status().isOk());

		deleteAs(admin, "/api/admin/guides/" + g[0]).andExpect(status().isOk());
		getAs(null, "/api/public/guides").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(admin, "/api/admin/guides?status=CLOSED").andExpect(jsonPath("$.data[0].licenseNumber").doesNotExist())
			.andExpect(jsonPath("$.data[0].bio").doesNotExist());
	}

	@Test
	void aSelfRegisteredGuideStartsPendingAndHidden() throws Exception {
		postAs(null, "/api/auth/register", """
				{"email":"self@example.test","password":"a-good-password","firstName":"Ali","lastName":"Fassi",
				 "role":"GUIDE","guide":{"city":"Fes","languages":["fr"]}}""").andExpect(status().isCreated());
		getAs(null, "/api/public/guides").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(admin, "/api/admin/guides").andExpect(jsonPath("$.data[0].certificationStatus").value("PENDING"))
			.andExpect(jsonPath("$.data[0].city").value("Fes"));
	}
}
