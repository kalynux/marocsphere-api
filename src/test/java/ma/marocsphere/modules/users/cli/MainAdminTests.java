package ma.marocsphere.modules.users.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.MigrationRunner;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.repositories.UserRepository;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.modules.users.services.UserService.MainAdminResult;
import ma.marocsphere.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The one-off commands that create the main SUPER_ADMIN (D-33, D-64) and the developers. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MainAdminTests {

	static final String PASSWORD = "a-long-admin-password";

	@Autowired
	MockMvc mvc;

	@Autowired
	MongoTemplate mongo;

	@Autowired
	MigrationRunner migrations;

	@Autowired
	UserService service;

	@Autowired
	UserRepository users;

	@Autowired
	PasswordEncoder passwords;

	@BeforeEach
	void freshDatabase() {
		mongo.getDb().drop();
		assertThat(migrations.up(false).ok()).isTrue();
	}

	@Test
	void createsTheAdminWhoCanThenSignIn() throws Exception {
		assertThat(service.createMainAdmin(" Owner@Example.com ", PASSWORD)).isEqualTo(MainAdminResult.CREATED);

		User admin = users.findByEmail("owner@example.com").orElseThrow();
		assertThat(admin.getRole()).isEqualTo(Role.SUPER_ADMIN);
		assertThat(admin.getCreatedAt()).isNotNull();
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"owner@example.com\",\"password\":\"" + PASSWORD + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.role").value("SUPER_ADMIN"));
	}

	@Test
	void doesNothingOnceAnAdminExists() {
		service.createMainAdmin("owner@example.com", PASSWORD);

		assertThat(service.createMainAdmin("second@example.com", PASSWORD)).isEqualTo(MainAdminResult.ADMIN_EXISTS);
		assertThat(users.existsByEmail("second@example.com")).isFalse();
		assertThat(AdminCli.report(MainAdminResult.ADMIN_EXISTS)).as("re-running is not an error").isZero();
	}

	@Test
	void refusesBadInput() {
		assertThat(service.createMainAdmin("owner@example.com", null)).isEqualTo(MainAdminResult.PASSWORD_TOO_SHORT);
		assertThat(service.createMainAdmin("owner@example.com", "short-pass")).isEqualTo(MainAdminResult.PASSWORD_TOO_SHORT);
		assertThat(service.createMainAdmin("owner@example.com", "é".repeat(40))).isEqualTo(MainAdminResult.PASSWORD_TOO_LONG);
		assertThat(service.createMainAdmin("not-an-email", PASSWORD)).isEqualTo(MainAdminResult.EMAIL_INVALID);
		User client = TestUsers.create(users, passwords, Role.CLIENT);
		assertThat(service.createMainAdmin(client.getEmail(), PASSWORD)).isEqualTo(MainAdminResult.EMAIL_TAKEN);
		assertThat(users.existsByRole(Role.SUPER_ADMIN)).isFalse();
		assertThat(AdminCli.report(MainAdminResult.EMAIL_TAKEN)).isEqualTo(1);
	}

	@Test
	void parsesTheCommandLine() {
		assertThat(AdminCli.parse(new String[] { "create-main", "--email", "a@b.co" }))
			.isEqualTo(new AdminCli.Command(AdminCli.Kind.MAIN, "a@b.co", false));
		assertThat(AdminCli.parse(new String[] { "create-developer", "--email", "a@b.co" }))
			.isEqualTo(new AdminCli.Command(AdminCli.Kind.DEVELOPER, "a@b.co", false));
		assertThat(AdminCli.parse(new String[] { "create-developer", "--email", "a@b.co", "--allow-production" }))
			.isEqualTo(new AdminCli.Command(AdminCli.Kind.DEVELOPER, "a@b.co", true));
		assertThat(AdminCli.parse(new String[] { "create-main", "--email", "a@b.co", "--allow-production" })).isNull();
		assertThat(AdminCli.parse(new String[] { "create-main" })).isNull();
		assertThat(AdminCli.parse(new String[] { "create-main", "--email" })).isNull();
		assertThat(AdminCli.parse(new String[] { "create-main", "--password", "x" })).isNull();
		assertThat(AdminCli.parse(new String[] {})).isNull();
	}

	@Test
	void createsDevelopersOutsideProductionOnlyWhenAsked() throws Exception {
		assertThat(service.createDeveloper("dev@example.com", PASSWORD)).isEqualTo(MainAdminResult.CREATED);
		assertThat(service.createDeveloper("dev2@example.com", PASSWORD)).as("several developers may exist")
			.isEqualTo(MainAdminResult.CREATED);
		assertThat(users.findByEmail("dev@example.com").orElseThrow().getRole()).isEqualTo(Role.DEVELOPER);
		assertThat(service.createDeveloper("dev@example.com", PASSWORD)).isEqualTo(MainAdminResult.EMAIL_TAKEN);
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"dev@example.com\",\"password\":\"" + PASSWORD + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.role").value("DEVELOPER"));

		AdminCli.Command dev = new AdminCli.Command(AdminCli.Kind.DEVELOPER, "x@y.co", false);
		assertThat(AdminCli.refusedInProduction(dev, "production")).isTrue();
		assertThat(AdminCli.refusedInProduction(dev, "preview")).isTrue();
		assertThat(AdminCli.refusedInProduction(dev, "development")).isFalse();
		assertThat(AdminCli.refusedInProduction(new AdminCli.Command(AdminCli.Kind.DEVELOPER, "x@y.co", true), "production"))
			.isFalse();
		assertThat(AdminCli.refusedInProduction(new AdminCli.Command(AdminCli.Kind.MAIN, "x@y.co", false), "production"))
			.isFalse();
	}
}
