package ma.marocsphere.modules.dmcs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** {@code /api/admin/dmcs}: DMC accounts hold no password and have no dashboard yet (3.2). */
class DmcControllerTests extends ApiTest {

	User admin;

	@BeforeEach
	void anAdmin() {
		admin = user(Role.ADMIN);
	}

	ResultActions create(String email) throws Exception {
		return postAs(admin, "/api/admin/dmcs", """
				{"account":{"email":"%s","firstName":"Rachid","lastName":"Bennani"},
				 "profile":{"companyName":"Atlas DMC","coverageArea":"South"}}""".formatted(email));
	}

	@Test
	void aDmcIsCreatedWithoutAPasswordAndCannotSignIn() throws Exception {
		String id = read(create("dmc@example.test").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.companyName").value("Atlas DMC")), "$.data.id");
		assertThat(users.findByEmail("dmc@example.test").orElseThrow().getPasswordHash()).isNull();
		postAs(null, "/api/auth/login", "{\"email\":\"dmc@example.test\",\"password\":\"anything-at-all\"}")
			.andExpect(status().isUnauthorized());

		putAs(admin, "/api/admin/dmcs/" + id, "{\"account\":%s,\"profile\":{\"companyName\":\"Atlas Travel\"}}"
			.formatted(identity("Rachid")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.companyName").value("Atlas Travel"))
			.andExpect(jsonPath("$.data.coverageArea").doesNotExist());
	}

	@Test
	void artisansAndGuidesCanBeLinkedToADmc() throws Exception {
		String dmc = read(create("dmc@example.test"), "$.data.id");
		postAs(admin, "/api/admin/artisans", """
				{"account":%s,"profile":{"craftCategory":"CARPETS"},"dmcId":"%s"}""".formatted(newAccount("a@example.test"), dmc))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.dmcId").value(dmc));
		postAs(admin, "/api/admin/guides", """
				{"account":%s,"profile":{"city":"Fes"},"dmcId":"%s"}""".formatted(newAccount("g@example.test"), dmc))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.dmcId").value(dmc));
	}

	@Test
	void listingIsOpenToAdminDataAndClosingHidesTheDmc() throws Exception {
		String id = read(create("dmc@example.test"), "$.data.id");
		create("other@example.test");
		getAs(user(Role.ADMIN_DATA), "/api/admin/dmcs").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(2)));
		create("dmc@example.test").andExpect(status().isConflict());
		postAs(user(Role.ADMIN_DATA), "/api/admin/dmcs", """
				{"account":{"email":"x@example.test","firstName":"A","lastName":"B"},"profile":{"companyName":"X"}}""").andExpect(status().isForbidden());
		// Refused before validation: an invalid body from ADMIN_DATA is still a 403.
		postAs(user(Role.ADMIN_DATA), "/api/admin/dmcs", "{}").andExpect(status().isForbidden());

		deleteAs(admin, "/api/admin/dmcs/" + id).andExpect(status().isOk());
		// A closed account can still be opened: anonymised, marked CLOSED.
		getAs(user(Role.SUPPORT), "/api/admin/dmcs/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.companyName").value("Atlas DMC"))
			.andExpect(jsonPath("$.data.account.status").value("CLOSED"));
		getAs(admin, "/api/admin/dmcs").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(admin, "/api/admin/dmcs?q=dmc").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void requestsAreValidated() throws Exception {
		postAs(admin, "/api/admin/dmcs", "{\"account\":{\"email\":\"bad\"},\"profile\":{}}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['account.email']").exists())
			.andExpect(jsonPath("$.error.details.fields['profile.companyName']").exists());
	}
}
