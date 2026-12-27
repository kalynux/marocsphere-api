package ma.marocsphere.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.auth.services.VerifiedEmailRoutes;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** What waits for a confirmed address, and what does not (launch plan P1.4, D-84). */
class VerifiedEmailRoutesTests extends ApiTest {

	static final String ID = new ObjectId().toHexString();

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping mappings;

	User unconfirmed(Role role) {
		User u = user(role);
		u.setEmailVerifiedAt(null);
		return users.save(u);
	}

	static void notVerified(ResultActions answer) throws Exception {
		answer.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("EMAIL_NOT_VERIFIED"));
	}

	static void letThrough(ResultActions answer) throws Exception {
		assertThat(answer.andReturn().getResponse().getContentAsString()).doesNotContain("EMAIL_NOT_VERIFIED");
	}

	@ParameterizedTest
	@CsvSource({ "CLIENT, /api/client/checkout", "CLIENT, /api/client/reservations",
			"CLIENT, /api/client/conversations", "CLIENT, /api/client/conversations/{id}/messages",
			"ARTISAN, /api/artisan/products/{id}/publish", "GUIDE, /api/guide/experiences/{id}/publish" })
	void waitsForTheLink(Role role, String path) throws Exception {
		User person = unconfirmed(role);
		String url = path.replace("{id}", ID);
		notVerified(postAs(person, url, "{}"));
		person.setEmailVerifiedAt(Instant.now());
		users.save(person);
		letThrough(postAs(person, url, "{}"));
	}

	@Test
	void theOtherRefusalsComeFirst() throws Exception {
		postAs(null, "/api/client/checkout", "{}").andExpect(status().isUnauthorized());
		postAs(unconfirmed(Role.ARTISAN), "/api/client/checkout", "{}").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
	}

	@ParameterizedTest
	@CsvSource({ "CLIENT, /api/client/checkout/quote", "CLIENT, /api/client/cart/merge",
			"CLIENT, /api/account/support/conversations", "ARTISAN, /api/artisan/products",
			"ARTISAN, /api/artisan/conversations/{id}/messages", "GUIDE, /api/guide/experiences",
			"GUIDE, /api/guide/conversations/{id}/messages" })
	void staysOpen(Role role, String path) throws Exception {
		letThrough(postAs(unconfirmed(role), path.replace("{id}", ID), "{}"));
	}

	@Test
	void everyRouteExists() {
		Set<String> declared = mappings.getHandlerMethods().keySet().stream()
			.flatMap(info -> info.getMethodsCondition().getMethods().stream()
				.flatMap(method -> info.getPatternValues().stream().map(path -> method + " " + path)))
			.collect(Collectors.toSet());
		assertThat(declared).containsAll(VerifiedEmailRoutes.ROUTES);
	}
}
