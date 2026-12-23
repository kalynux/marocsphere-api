package ma.marocsphere.modules.cooperatives;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** {@code /api/public/cooperatives/search} and {@code /api/admin/cooperatives} (3.2). */
class CooperativeControllerTests extends ApiTest {

	@Autowired
	ArtisanRepository artisans;

	User admin;

	@BeforeEach
	void anAdmin() {
		admin = user(Role.ADMIN);
	}

	String cooperative(String name, String city) throws Exception {
		return read(postAs(admin, "/api/admin/cooperatives", "{\"name\":\"%s\",\"city\":\"%s\"}".formatted(name, city))
			.andExpect(status().isCreated()), "$.data.id");
	}

	/** An artisan of the given cooperative: its profile id. */
	String artisanOf(String cooperativeId, String email) throws Exception {
		return read(postAs(admin, "/api/admin/artisans", """
				{"account":%s,"profile":{"craftCategory":"Argan oil","cooperativeId":"%s"}}"""
			.formatted(newAccount(email), cooperativeId)).andExpect(status().isCreated()), "$.data.id");
	}

	@Test
	void searchFindsByNormalisedNameWithPrefixesFirst() throws Exception {
		cooperative("Tifaout Argan", "Agadir");
		cooperative("Coopérative Al Amal", "Fes");
		cooperative("Amal Tissage", "Fes");

		getAs(null, "/api/public/cooperatives/search?q=AMAL").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].name").value("Amal Tissage"));
		getAs(null, "/api/public/cooperatives/search?q=cooperative").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].city").value("Fes"));
		getAs(null, "/api/public/cooperatives/search?q=.*").andExpect(status().isBadRequest());
		getAs(null, "/api/public/cooperatives/search?q=a.m.a.l").andExpect(jsonPath("$.data", hasSize(2)));
		getAs(null, "/api/public/cooperatives/search?q=a").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.q").exists());
	}

	@Test
	void namesAreUniqueOnceNormalised() throws Exception {
		String id = cooperative("Al Amal", "Fes");
		postAs(admin, "/api/admin/cooperatives", "{\"name\":\"AL  amal\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("COOPERATIVE_NAME_TAKEN"));
		String other = cooperative("Tifaout", "Agadir");
		putAs(admin, "/api/admin/cooperatives/" + other, "{\"name\":\"al amal\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.details.existingId").value(id));
		// Renaming to its own name, written differently, is fine.
		putAs(admin, "/api/admin/cooperatives/" + id, "{\"name\":\"AL AMAL\",\"city\":\"Meknes\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("AL AMAL"))
			.andExpect(jsonPath("$.data.city").value("Meknes"));
	}

	@Test
	void theAdminListCountsArtisans() throws Exception {
		String amal = cooperative("Al Amal", "Fes");
		cooperative("Tifaout", "Agadir");
		artisanOf(amal, "a@example.test");
		artisanOf(amal, "b@example.test");
		getAs(admin, "/api/admin/cooperatives").andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].name").value("Al Amal"))
			.andExpect(jsonPath("$.data[0].artisanCount").value(2))
			.andExpect(jsonPath("$.data[1].artisanCount").value(0));
		getAs(admin, "/api/admin/cooperatives?q=tif").andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void aCooperativeWithArtisansCannotBeDeleted() throws Exception {
		String amal = cooperative("Al Amal", "Fes");
		String artisan = artisanOf(amal, "a@example.test");
		deleteAs(admin, "/api/admin/cooperatives/" + amal).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("COOPERATIVE_IN_USE"))
			.andExpect(jsonPath("$.error.details.artisanCount").value(1));

		String empty = cooperative("Tifaout", "Agadir");
		deleteAs(admin, "/api/admin/cooperatives/" + empty).andExpect(status().isOk());
		deleteAs(admin, "/api/admin/cooperatives/" + empty).andExpect(status().isNotFound());
		assertThat(artisans.findById(artisan).orElseThrow().getCooperativeId()).isEqualTo(amal);
	}

	@Test
	void mergingMovesTheArtisansAndRemovesTheDuplicate() throws Exception {
		String keep = cooperative("Al Amal", "Fes");
		String duplicate = cooperative("Amal Fes", "Fes");
		String a = artisanOf(duplicate, "a@example.test");
		artisanOf(keep, "b@example.test");

		postAs(admin, "/api/admin/cooperatives/" + duplicate + "/merge", "{\"intoId\":\"%s\"}".formatted(keep))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(keep))
			.andExpect(jsonPath("$.data.artisanCount").value(2));
		assertThat(artisans.findById(a).orElseThrow().getCooperativeId()).isEqualTo(keep);
		getAs(admin, "/api/admin/cooperatives").andExpect(jsonPath("$.data", hasSize(1)));

		postAs(admin, "/api/admin/cooperatives/" + keep + "/merge", "{\"intoId\":\"%s\"}".formatted(keep))
			.andExpect(status().isBadRequest());
		postAs(admin, "/api/admin/cooperatives/" + keep + "/merge", "{\"intoId\":\"%s\"}".formatted(duplicate))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.intoId").exists());
		postAs(admin, "/api/admin/cooperatives/" + duplicate + "/merge", "{\"intoId\":\"%s\"}".formatted(keep))
			.andExpect(status().isNotFound());
	}

	@Test
	void onlyAdminsManageCooperatives() throws Exception {
		getAs(user(Role.ADMIN_DATA), "/api/admin/cooperatives").andExpect(status().isOk());
		postAs(user(Role.ADMIN_DATA), "/api/admin/cooperatives", "{\"name\":\"X\"}").andExpect(status().isForbidden());
		postAs(user(Role.SUPPORT), "/api/admin/cooperatives", "{\"name\":\"X\"}").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("COOPERATIVES_EDIT"));
		postAs(user(Role.ARTISAN), "/api/admin/cooperatives", "{\"name\":\"X\"}").andExpect(status().isForbidden());
		postAs(null, "/api/admin/cooperatives", "{\"name\":\"X\"}").andExpect(status().isUnauthorized());
	}
}
