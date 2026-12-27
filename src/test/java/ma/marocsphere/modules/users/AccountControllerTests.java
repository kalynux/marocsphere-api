package ma.marocsphere.modules.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

/** {@code PUT /api/account/me} and {@code PUT /api/account/password} (3.2). */
class AccountControllerTests extends ApiTest {

	static String passwordChange(String current, String next) {
		return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
	}

	@Test
	void everyRoleUpdatesItsOwnIdentity() throws Exception {
		for (Role role : new Role[] { Role.CLIENT, Role.ARTISAN, Role.GUIDE, Role.ADMIN }) {
			User user = user(role);
			putAs(user, "/api/account/me", identity("Yasmine")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.firstName").value("Yasmine"))
				.andExpect(jsonPath("$.data.preferredLanguage").value("ar"))
				.andExpect(jsonPath("$.data.email").value(user.getEmail()));
			assertThat(users.findById(user.getId()).orElseThrow().getPhone()).isEqualTo("+212611111111");
		}
	}

	@Test
	void identityIsValidatedAndEmailIsNotChangedHere() throws Exception {
		User user = user(Role.CLIENT);
		putAs(user, "/api/account/me", "{\"firstName\":\"\",\"lastName\":\"X\",\"preferredLanguage\":\"french\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.firstName").exists())
			.andExpect(jsonPath("$.error.details.fields.preferredLanguage").exists());
		putAs(user, "/api/account/me", "{\"firstName\":\"A\",\"lastName\":\"B\",\"email\":\"new@example.test\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.email").value(user.getEmail()));
	}

	@Test
	void anonymousCannotUpdate() throws Exception {
		putAs(null, "/api/account/me", identity("X")).andExpect(status().isUnauthorized());
		putAs(null, "/api/account/password", passwordChange("a", "b")).andExpect(status().isUnauthorized());
	}

	@Test
	void passwordChangeEndsOldSessionsAndOpensANewOne() throws Exception {
		User user = user(Role.CLIENT);
		String oldBearer = TestUsers.bearer(jwt, user);

		MvcResult changed = call(withJson(put("/api/account/password"), passwordChange(TestUsers.PASSWORD, "a-new-password")),
				oldBearer)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Password changed"))
			.andExpect(cookie().exists(AuthCookieProperties.NAME))
			.andReturn();

		// The token from before the change, issued in the same second, no longer opens anything.
		call(get("/api/account/me"), oldBearer).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));

		Cookie fresh = new Cookie(AuthCookieProperties.NAME,
				changed.getResponse().getCookie(AuthCookieProperties.NAME).getValue());
		mvc.perform(get("/api/account/me").cookie(fresh)).andExpect(status().isOk());

		postAs(null, "/api/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.getEmail(), TestUsers.PASSWORD))
			.andExpect(status().isUnauthorized());
		MvcResult login = postAs(null, "/api/auth/login",
				"{\"email\":\"%s\",\"password\":\"a-new-password\"}".formatted(user.getEmail()))
			.andExpect(status().isOk())
			.andReturn();
		// A login in the same second as the change still opens a working session.
		mvc.perform(get("/api/account/me").cookie(new Cookie(AuthCookieProperties.NAME,
				login.getResponse().getCookie(AuthCookieProperties.NAME).getValue())))
			.andExpect(status().isOk());
	}

	@Test
	void wrongCurrentPasswordIsRefusedAndKeepsTheSession() throws Exception {
		User user = user(Role.GUIDE);
		String bearer = TestUsers.bearer(jwt, user);
		call(withJson(put("/api/account/password"), passwordChange("not-my-password", "a-new-password")), bearer)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("AUTH_WRONG_PASSWORD"));
		call(get("/api/account/me"), bearer).andExpect(status().isOk());
	}

	@Test
	void newPasswordIsValidated() throws Exception {
		User user = user(Role.CLIENT);
		putAs(user, "/api/account/password", passwordChange(TestUsers.PASSWORD, "short"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.newPassword").exists());
	}

	@Test
	void aStaffPasswordHasAtLeastTwelveCharacters() throws Exception {
		for (Role role : Role.STAFF) {
			User member = user(role);
			putAs(member, "/api/account/password", passwordChange(TestUsers.PASSWORD, "eleven-char"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.details.fields.newPassword").value("A staff password is at least 12 characters"));
			putAs(member, "/api/account/password", passwordChange(TestUsers.PASSWORD, "twelve-chars"))
				.andExpect(status().isOk());
		}
		putAs(user(Role.CLIENT), "/api/account/password", passwordChange(TestUsers.PASSWORD, "8-chars!"))
			.andExpect(status().isOk());
	}

	@Test
	void theBearerHeaderStillWinsOverTheCookieAfterAChange() throws Exception {
		User user = user(Role.CLIENT);
		String oldBearer = TestUsers.bearer(jwt, user);
		putAs(user, "/api/account/password", passwordChange(TestUsers.PASSWORD, "a-new-password"))
			.andExpect(status().isOk());
		// A header token from before the change is refused even with no cookie at all.
		mvc.perform(get("/api/account/me").header(HttpHeaders.AUTHORIZATION, oldBearer))
			.andExpect(status().isUnauthorized());
	}
}
