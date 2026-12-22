package ma.marocsphere.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.JwtService;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.MigrationRunner;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base of the API tests: an empty, migrated database before each test, and short helpers to
 * call the API as someone ({@code null} = anonymous).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class ApiTest {

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected MongoTemplate mongo;

	@Autowired
	protected MigrationRunner migrations;

	@Autowired
	protected UserRepository users;

	@Autowired
	protected PasswordEncoder passwords;

	@Autowired
	protected JwtService jwt;

	@BeforeEach
	void freshDatabase() {
		mongo.getDb().drop();
		assertThat(migrations.up(false).ok()).isTrue();
	}

	protected User user(Role role) {
		return TestUsers.create(users, passwords, role);
	}

	/** A token for an account known only by id (one an admin call created). */
	protected String bearerOf(String userId, Role role) {
		return "Bearer " + jwt.issue(userId, role).value();
	}

	protected ResultActions call(AbstractMockHttpServletRequestBuilder<?> request, User as) throws Exception {
		return call(request, as == null ? null : TestUsers.bearer(jwt, as));
	}

	protected ResultActions call(AbstractMockHttpServletRequestBuilder<?> request, String bearer) throws Exception {
		if (bearer != null) {
			request.header(HttpHeaders.AUTHORIZATION, bearer);
		}
		return mvc.perform(request);
	}

	protected ResultActions getAs(User as, String path) throws Exception {
		return call(get(path), as);
	}

	protected ResultActions postAs(User as, String path, String json) throws Exception {
		return call(withJson(post(path), json), as);
	}

	protected ResultActions putAs(User as, String path, String json) throws Exception {
		return call(withJson(put(path), json), as);
	}

	protected ResultActions patchAs(User as, String path, String json) throws Exception {
		return call(withJson(patch(path), json), as);
	}

	protected ResultActions deleteAs(User as, String path) throws Exception {
		return call(delete(path), as);
	}

	protected static MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder request, String json) {
		return json == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(json);
	}

	/** A value read from the response body, e.g. {@code read(result, "$.data.id")}. */
	protected static <T> T read(ResultActions result, String path) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
	}

	/** The {@code account} block of the admin create and update calls. */
	protected static String newAccount(String email) {
		return """
				{"email":"%s","password":"initial-password","firstName":"Amina","lastName":"Tazi",
				 "phone":"+212600000000","nationality":"MA","preferredLanguage":"fr"}""".formatted(email);
	}

	protected static String identity(String firstName) {
		return """
				{"firstName":"%s","lastName":"Tazi","phone":"+212611111111","nationality":"MA","preferredLanguage":"ar"}"""
			.formatted(firstName);
	}
}
