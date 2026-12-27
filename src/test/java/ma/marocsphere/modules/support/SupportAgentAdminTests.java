package ma.marocsphere.modules.support;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;

/** {@code /api/admin/support-agents} (3.7). */
class SupportAgentAdminTests extends ApiTest {

	static final String PATH = "/api/admin/support-agents";

	String create(User admin, String email) throws Exception {
		return read(postAs(admin, PATH, """
				{"account":%s,"profile":{"specialty":"Paiements","coverageArea":"Maroc"}}""".formatted(newAccount(email)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.account.email").value(email))
			.andExpect(jsonPath("$.data.specialty").value("Paiements")), "$.data.id");
	}

	@Test
	void anAdminCreatesEditsSuspendsAndClosesAnAgent() throws Exception {
		User admin = user(Role.ADMIN);
		String id = create(admin, "agent@example.test");

		postAs(null, "/api/auth/login", "{\"email\":\"agent@example.test\",\"password\":\"initial-password\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.role").value("SUPPORT"))
			.andExpect(jsonPath("$.data.user.profileId").value(id));

		User data = user(Role.ADMIN_DATA);
		getAs(data, PATH).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
		getAs(data, PATH + "/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.data.coverageArea").value("Maroc"));
		postAs(data, PATH, "{}").andExpect(status().isForbidden());

		putAs(admin, PATH + "/" + id, """
				{"account":%s,"profile":{"specialty":"Réservations"}}""".formatted(identity("Salma")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.firstName").value("Salma"))
			.andExpect(jsonPath("$.data.specialty").value("Réservations"))
			.andExpect(jsonPath("$.data.coverageArea").doesNotExist());

		postAs(admin, PATH + "/" + id + "/suspend", "{\"reason\":\"Left\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.status").value("SUSPENDED"));
		postAs(admin, PATH + "/" + id + "/reactivate", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.status").value("ENABLED"));
		deleteAs(admin, PATH + "/" + id).andExpect(status().isOk());
		getAs(admin, PATH).andExpect(jsonPath("$.data", hasSize(0)));
		getAs(admin, PATH + "?status=CLOSED").andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void anAgentNeedsAFirstPassword() throws Exception {
		postAs(user(Role.ADMIN), PATH, """
				{"account":{"email":"nopass@example.test","firstName":"A","lastName":"B"}}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['account.password']").exists());
		postAs(user(Role.ADMIN), PATH, """
				{"account":{"email":"short@example.test","password":"eleven-char","firstName":"A","lastName":"B"}}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['account.password']").value("A staff password is at least 12 characters"));
		User agent = user(Role.SUPPORT);
		getAs(agent, PATH).andExpect(status().isOk());
		postAs(agent, PATH, """
				{"account":{"email":"other@example.test","password":"initial-password","firstName":"A","lastName":"B"}}""")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("SUPPORT_STAFF_EDIT"));
		getAs(user(Role.ADMIN), PATH + "/nope").andExpect(status().isNotFound());
	}
}
