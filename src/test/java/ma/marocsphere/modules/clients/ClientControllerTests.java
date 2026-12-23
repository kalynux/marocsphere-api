package ma.marocsphere.modules.clients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** {@code /api/client} (own profile, addresses) and {@code /api/admin/clients} (3.2). */
class ClientControllerTests extends ApiTest {

	@Autowired
	ClientRepository clients;

	User client;

	@BeforeEach
	void aClient() {
		client = user(Role.CLIENT);
		clients.save(new Client(client.getId()));
	}

	static String address(String city, Boolean isDefault) {
		return """
				{"fullName":"Sara Alami","phone":"+33600000000","line1":"12 rue des Lilas","city":"%s",
				 "postalCode":"75011","countryCode":"FR"%s}""".formatted(city,
				isDefault == null ? "" : ",\"isDefault\":" + isDefault);
	}

	String add(String city, Boolean isDefault) throws Exception {
		return read(postAs(client, "/api/client/addresses", address(city, isDefault)).andExpect(status().isCreated()),
				"$.data.id");
	}

	List<Address> stored() {
		return clients.findByUserId(client.getId()).orElseThrow().getAddresses();
	}

	static String defaultCity(List<Address> list) {
		List<Address> defaults = list.stream().filter(a -> Boolean.TRUE.equals(a.isDefault())).toList();
		assertThat(defaults).as("exactly one default").hasSize(1);
		return defaults.getFirst().city();
	}

	// ── Own ──────────────────────────────────────────────────────────────────

	@Test
	void meShowsTheProfileWithItsAccount() throws Exception {
		getAs(client, "/api/client/me").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.email").value(client.getEmail()))
			.andExpect(jsonPath("$.data.addresses", hasSize(0)));
	}

	@Test
	void onlyClientsReachTheClientArea() throws Exception {
		getAs(null, "/api/client/me").andExpect(status().isUnauthorized());
		getAs(user(Role.ARTISAN), "/api/client/me").andExpect(status().isForbidden());
		getAs(user(Role.ADMIN), "/api/client/addresses").andExpect(status().isForbidden());
	}

	@Test
	void theFirstAddressIsTheDefaultAndANewDefaultTakesOver() throws Exception {
		add("Paris", null);
		add("Lyon", false);
		assertThat(defaultCity(stored())).isEqualTo("Paris");
		add("Nice", true);
		assertThat(defaultCity(stored())).isEqualTo("Nice");
		getAs(client, "/api/client/addresses").andExpect(jsonPath("$.data", hasSize(3)));
	}

	@Test
	void updatingKeepsExactlyOneDefault() throws Exception {
		String paris = add("Paris", null);
		String lyon = add("Lyon", null);
		putAs(client, "/api/client/addresses/" + lyon, address("Lyon", true)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.isDefault").value(true));
		assertThat(defaultCity(stored())).isEqualTo("Lyon");
		// Un-marking the default hands it to another address.
		putAs(client, "/api/client/addresses/" + lyon, address("Lyon", false)).andExpect(status().isOk());
		assertThat(defaultCity(stored())).isEqualTo("Paris");
		// The only address stays the default.
		deleteAs(client, "/api/client/addresses/" + lyon).andExpect(status().isOk());
		putAs(client, "/api/client/addresses/" + paris, address("Paris", false)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.isDefault").value(true));
	}

	@Test
	void deletingTheDefaultPassesItOn() throws Exception {
		String paris = add("Paris", null);
		add("Lyon", null);
		deleteAs(client, "/api/client/addresses/" + paris).andExpect(status().isOk());
		assertThat(stored()).hasSize(1);
		assertThat(defaultCity(stored())).isEqualTo("Lyon");
		deleteAs(client, "/api/client/addresses/" + paris).andExpect(status().isNotFound());
	}

	@Test
	void addressesAreValidatedAndLimited() throws Exception {
		postAs(client, "/api/client/addresses", "{\"fullName\":\"\",\"countryCode\":\"France\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.fullName").exists())
			.andExpect(jsonPath("$.error.details.fields.countryCode").exists())
			.andExpect(jsonPath("$.error.details.fields.line1").exists());
		for (int i = 0; i < ClientService.MAX_ADDRESSES; i++) {
			add("City " + i, null);
		}
		postAs(client, "/api/client/addresses", address("One more", null)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CLIENT_ADDRESS_LIMIT_REACHED"));
	}

	@Test
	void aClientCannotTouchAnotherClientsAddress() throws Exception {
		String paris = add("Paris", null);
		User other = user(Role.CLIENT);
		clients.save(new Client(other.getId()));
		putAs(other, "/api/client/addresses/" + paris, address("Lyon", null)).andExpect(status().isNotFound());
		deleteAs(other, "/api/client/addresses/" + paris).andExpect(status().isNotFound());
		assertThat(stored()).hasSize(1);
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	ResultActions adminCreate(User admin, String email) throws Exception {
		return postAs(admin, "/api/admin/clients", "{\"account\":%s}".formatted(newAccount(email)));
	}

	@Test
	void adminCreatesAClientWhoCanSignInAndChangeThePassword() throws Exception {
		User admin = user(Role.ADMIN);
		String id = read(adminCreate(admin, "New.Client@Example.test").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.account.email").value("new.client@example.test")), "$.data.id");
		assertThat(clients.findById(id)).isPresent();
		postAs(null, "/api/auth/login", "{\"email\":\"new.client@example.test\",\"password\":\"initial-password\"}")
			.andExpect(status().isOk());
		adminCreate(admin, "new.client@example.test").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("AUTH_EMAIL_TAKEN"));
	}

	@Test
	void adminMustGiveAPassword() throws Exception {
		postAs(user(Role.ADMIN), "/api/admin/clients",
				"{\"account\":{\"email\":\"np@example.test\",\"firstName\":\"A\",\"lastName\":\"B\"}}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['account.password']").exists());
	}

	@Test
	void adminListsSearchesAndFiltersClients() throws Exception {
		User admin = user(Role.ADMIN);
		adminCreate(admin, "karim@example.test").andExpect(status().isCreated());
		getAs(admin, "/api/admin/clients").andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.meta.total").value(2));
		getAs(admin, "/api/admin/clients?q=KARIM").andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].account.email").value("karim@example.test"));
		getAs(admin, "/api/admin/clients?q=.*").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(admin, "/api/admin/clients?limit=1&page=2").andExpect(jsonPath("$.data", hasSize(1)));
		getAs(admin, "/api/admin/clients?limit=500").andExpect(status().isBadRequest());
		getAs(admin, "/api/admin/clients?status=SUSPENDED").andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void adminDataReadsButDoesNotWrite() throws Exception {
		User data = user(Role.ADMIN_DATA);
		getAs(data, "/api/admin/clients").andExpect(status().isOk());
		adminCreate(data, "x@example.test").andExpect(status().isForbidden());
		String id = clients.findByUserId(client.getId()).orElseThrow().getId();
		postAs(data, "/api/admin/clients/" + id + "/suspend", null).andExpect(status().isForbidden());
		deleteAs(data, "/api/admin/clients/" + id).andExpect(status().isForbidden());
		getAs(data, "/api/admin/clients/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.account.userId").value(client.getId()));
		getAs(data, "/api/admin/clients/000000000000000000000000").andExpect(status().isNotFound());
		getAs(client, "/api/admin/clients/" + id).andExpect(status().isForbidden());
		User support = user(Role.SUPPORT);
		getAs(support, "/api/admin/clients").andExpect(status().isOk());
		deleteAs(support, "/api/admin/clients/" + id).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ACCOUNTS_CLOSE"));
	}

	@Test
	void suspendEndsTheSessionsAndReactivateRestoresSignIn() throws Exception {
		User admin = user(Role.ADMIN);
		String id = clients.findByUserId(client.getId()).orElseThrow().getId();
		postAs(admin, "/api/admin/clients/" + id + "/suspend", "{\"reason\":\"Chargebacks\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.status").value("SUSPENDED"))
			.andExpect(jsonPath("$.data.account.suspendedReason").value("Chargebacks"));
		getAs(client, "/api/client/me").andExpect(status().isUnauthorized());
		getAs(admin, "/api/admin/clients?status=SUSPENDED").andExpect(jsonPath("$.data", hasSize(1)));

		postAs(admin, "/api/admin/clients/" + id + "/reactivate", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.status").value("ENABLED"))
			.andExpect(jsonPath("$.data.account.suspendedReason").doesNotExist());
		getAs(client, "/api/client/me").andExpect(status().isOk());
	}

	@Test
	void adminUpdatesTheIdentity() throws Exception {
		String id = clients.findByUserId(client.getId()).orElseThrow().getId();
		putAs(user(Role.ADMIN), "/api/admin/clients/" + id, "{\"account\":%s}".formatted(identity("Leila")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.firstName").value("Leila"));
		putAs(user(Role.ADMIN), "/api/admin/clients/" + "0".repeat(24), "{\"account\":%s}".formatted(identity("X")))
			.andExpect(status().isNotFound());
		putAs(user(Role.ADMIN), "/api/admin/clients/not-an-id", "{\"account\":%s}".formatted(identity("X")))
			.andExpect(status().isNotFound());
	}

	@Test
	void closingAnonymisesAndHidesTheAccount() throws Exception {
		User admin = user(Role.ADMIN);
		add("Paris", null);
		String id = clients.findByUserId(client.getId()).orElseThrow().getId();
		deleteAs(admin, "/api/admin/clients/" + id).andExpect(status().isOk());

		User closed = users.findById(client.getId()).orElseThrow();
		assertThat(closed.getStatus()).isEqualTo(UserStatus.CLOSED);
		assertThat(closed.getEmail()).isEqualTo("closed+" + client.getId() + "@closed.invalid");
		assertThat(closed.getPasswordHash()).isNull();
		assertThat(closed.getFirstName()).isNotEqualTo("Test");
		assertThat(closed.getPhone()).isNull();
		assertThat(stored()).isEmpty();

		getAs(client, "/api/client/me").andExpect(status().isUnauthorized());
		getAs(admin, "/api/admin/clients").andExpect(jsonPath("$.data", hasSize(0)));
		getAs(admin, "/api/admin/clients?status=CLOSED").andExpect(jsonPath("$.data", hasSize(1)));
		putAs(admin, "/api/admin/clients/" + id, "{\"account\":%s}".formatted(identity("X")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ACCOUNT_CLOSED"));
		// The email can be used again.
		adminCreate(admin, client.getEmail()).andExpect(status().isCreated());
	}
}
