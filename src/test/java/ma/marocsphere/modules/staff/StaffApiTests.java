package ma.marocsphere.modules.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;

/** {@code /api/admin/staff}, the permission matrices and the audit log (3.10, D-64, D-65). */
class StaffApiTests extends ApiTest {

	static String create(Role role, String email) {
		return "{\"role\":\"%s\",\"account\":%s}".formatted(role, newAccount(email));
	}

	static String matrix(List<String> grants, List<String> revocations) {
		return "{\"grants\":%s,\"revocations\":%s}".formatted(json(grants), json(revocations));
	}

	static String json(List<String> codes) {
		return codes.stream().map(c -> "\"" + c + "\"").reduce((a, b) -> a + "," + b).map(s -> "[" + s + "]").orElse("[]");
	}

	// ── Levels ───────────────────────────────────────────────────────────────

	@Test
	void aSuperAdminCreatesTheLevelsBelowAndAnotherSuperAdmin() throws Exception {
		User superAdmin = user(Role.SUPER_ADMIN);
		for (Role role : List.of(Role.ADMIN, Role.ADMIN_DATA, Role.SUPER_ADMIN)) {
			postAs(superAdmin, "/api/admin/staff", create(role, role.name().toLowerCase() + "@example.com"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.role").value(role.name()))
				.andExpect(jsonPath("$.data.account.email").value(role.name().toLowerCase() + "@example.com"));
		}
		String other = users.findByEmail("super_admin@example.com").orElseThrow().getId();
		postAs(superAdmin, "/api/admin/staff/" + other + "/suspend", "{\"reason\":\"test\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
		getAs(superAdmin, "/api/admin/staff/" + other).andExpect(status().isOk());

		postAs(user(Role.DEVELOPER), "/api/admin/staff/" + other + "/suspend", "{\"reason\":\"test\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.status").value("SUSPENDED"));
	}

	@Test
	void developersAndSupportAgentsAreNotCreatedHere() throws Exception {
		User developer = user(Role.DEVELOPER);
		postAs(developer, "/api/admin/staff", create(Role.DEVELOPER, "dev@example.com"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.role").exists());
		postAs(developer, "/api/admin/staff", create(Role.SUPPORT, "s@example.com"))
			.andExpect(status().isBadRequest());
		postAs(developer, "/api/admin/staff", create(Role.CLIENT, "c@example.com"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void anAdminSeesAdminsButManagesOnlyBelow() throws Exception {
		User admin = user(Role.ADMIN);
		User otherAdmin = user(Role.ADMIN);
		User support = user(Role.SUPPORT);

		postAs(admin, "/api/admin/staff", create(Role.ADMIN, "a2@example.com"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ADMIN_STAFF_EDIT"));
		getAs(admin, "/api/admin/staff?role=ADMIN").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(2));
		getAs(admin, "/api/admin/staff/" + otherAdmin.getId()).andExpect(status().isOk());
		putAs(admin, "/api/admin/staff/" + otherAdmin.getId(), identity("Nope")).andExpect(status().isForbidden());
		getAs(admin, "/api/admin/staff?role=SUPER_ADMIN").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("SUPER_ADMIN_STAFF_VIEW"));

		putAs(admin, "/api/admin/staff/" + support.getId(), identity("Salma")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.firstName").value("Salma"));
		postAs(admin, "/api/admin/staff/" + support.getId() + "/suspend", null).andExpect(status().isOk());
		postAs(admin, "/api/admin/staff/" + support.getId() + "/reactivate", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.status").value("ENABLED"));
	}

	@Test
	void theListCoversOnlyWhatTheCallerMaySee() throws Exception {
		user(Role.DEVELOPER);
		user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		user(Role.ADMIN_DATA);
		User support = user(Role.SUPPORT);
		user(Role.CLIENT);

		getAs(admin, "/api/admin/staff").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(2));
		getAs(support, "/api/admin/staff").andExpect(status().isOk()).andExpect(jsonPath("$.meta.total").value(1));
		getAs(user(Role.DEVELOPER), "/api/admin/staff").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(6));
		getAs(admin, "/api/admin/staff?role=CLIENT").andExpect(status().isBadRequest());
		getAs(user(Role.CLIENT), "/api/admin/staff").andExpect(status().isForbidden());
	}

	@Test
	void nobodyActsOnTheirOwnAccountHere() throws Exception {
		User developer = user(Role.DEVELOPER);
		postAs(developer, "/api/admin/staff/" + developer.getId() + "/suspend", null).andExpect(status().isForbidden());
		deleteAs(developer, "/api/admin/staff/" + developer.getId()).andExpect(status().isForbidden());
		getAs(developer, "/api/admin/staff/" + developer.getId()).andExpect(status().isOk());
		User support = user(Role.SUPPORT);
		getAs(support, "/api/admin/staff/" + support.getId())
			.andExpect(status().isOk());
	}

	@Test
	void closingAStaffAccountAnonymisesIt() throws Exception {
		User superAdmin = user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		deleteAs(superAdmin, "/api/admin/staff/" + admin.getId()).andExpect(status().isOk());
		assertThat(users.findById(admin.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.CLOSED);
		getAs(superAdmin, "/api/admin/staff/" + admin.getId()).andExpect(status().isNotFound());
		getAs(superAdmin, "/api/admin/staff/" + user(Role.CLIENT).getId())
			.andExpect(status().isNotFound());
	}

	// ── Permission matrices ──────────────────────────────────────────────────

	@Test
	void aGrantLetsAnAdminCreateADataAccount() throws Exception {
		User superAdmin = user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		postAs(admin, "/api/admin/staff", create(Role.ADMIN_DATA, "data@example.com")).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("DATA_STAFF_EDIT"));

		putAs(superAdmin, "/api/admin/staff/" + admin.getId() + "/permissions",
				matrix(List.of("DATA_STAFF_VIEW", "DATA_STAFF_EDIT"), List.of()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.editable").value(true))
			.andExpect(jsonPath("$.data.permissions[?(@.code=='DATA_STAFF_EDIT')].granted").value(true))
			.andExpect(jsonPath("$.data.permissions[?(@.code=='DATA_STAFF_EDIT')].effective").value(true));

		postAs(admin, "/api/admin/staff", create(Role.ADMIN_DATA, "data@example.com")).andExpect(status().isCreated());
		getAs(admin, "/api/account/permissions").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("ADMIN"))
			.andExpect(jsonPath("$.data.level").value(2))
			.andExpect(jsonPath("$.data.permissions[?(@=='DATA_STAFF_EDIT')]").exists());
	}

	@Test
	void aRevocationAppliesOnTheNextRequest() throws Exception {
		User superAdmin = user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		getAs(admin, "/api/admin/stats").andExpect(status().isOk());

		putAs(superAdmin, "/api/admin/staff/" + admin.getId() + "/permissions", matrix(List.of(), List.of("STATS_VIEW")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.permissions[?(@.code=='STATS_VIEW')].revoked").value(true));
		getAs(admin, "/api/admin/stats").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("STATS_VIEW"));

		putAs(superAdmin, "/api/admin/staff/" + admin.getId() + "/permissions", matrix(List.of(), List.of())).andExpect(status().isOk());
		getAs(admin, "/api/admin/stats").andExpect(status().isOk());
	}

	@Test
	void theMatrixRulesHold() throws Exception {
		User developer = user(Role.DEVELOPER);
		User superAdmin = user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		User support = user(Role.SUPPORT);
		String adminMatrix = "/api/admin/staff/" + admin.getId() + "/permissions";

		putAs(superAdmin, adminMatrix, matrix(List.of("PERMISSIONS_MANAGE"), List.of()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['grants[0]']").exists());
		putAs(superAdmin, adminMatrix, matrix(List.of("NO_SUCH_THING"), List.of())).andExpect(status().isBadRequest());
		putAs(superAdmin, adminMatrix, matrix(List.of("DATA_STAFF_EDIT"), List.of("DATA_STAFF_EDIT")))
			.andExpect(status().isBadRequest());
		putAs(superAdmin, "/api/admin/staff/" + user(Role.ADMIN_DATA).getId() + "/permissions",
				matrix(List.of("ACCOUNTS_EDIT"), List.of()))
			.andExpect(status().isBadRequest());

		putAs(admin, "/api/admin/staff/" + support.getId() + "/permissions", matrix(List.of("ACCOUNTS_CLOSE"), List.of()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("PERMISSIONS_MANAGE"));
		putAs(superAdmin, "/api/admin/staff/" + superAdmin.getId() + "/permissions", matrix(List.of(), List.of()))
			.andExpect(status().isForbidden());
		putAs(superAdmin, "/api/admin/staff/" + user(Role.SUPER_ADMIN).getId() + "/permissions", matrix(List.of(), List.of())).andExpect(status().isForbidden());
		putAs(developer, "/api/admin/staff/" + superAdmin.getId() + "/permissions", matrix(List.of(), List.of("AUDIT_VIEW")))
			.andExpect(status().isOk());
		getAs(superAdmin, "/api/admin/audit").andExpect(status().isForbidden());

		getAs(superAdmin, "/api/admin/staff/" + developer.getId() + "/permissions").andExpect(status().isForbidden());
		getAs(admin, adminMatrix).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.editable").value(false));
		getAs(admin, "/api/admin/staff/" + support.getId() + "/permissions").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("PERMISSIONS_VIEW"));
	}

	@Test
	void aGiverMustHoldWhatTheyGive() throws Exception {
		User developer = user(Role.DEVELOPER);
		User superAdmin = user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		putAs(developer, "/api/admin/staff/" + superAdmin.getId() + "/permissions", matrix(List.of(), List.of("GUIDES_CERTIFY")))
			.andExpect(status().isOk());
		putAs(superAdmin, "/api/admin/staff/" + admin.getId() + "/permissions", matrix(List.of("DATA_STAFF_EDIT"), List.of()))
			.andExpect(status().isOk());
		putAs(superAdmin, "/api/admin/staff/" + user(Role.SUPPORT).getId() + "/permissions",
				matrix(List.of("GUIDES_CERTIFY"), List.of()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("GUIDES_CERTIFY"));
	}

	// ── What SUPPORT does by default ─────────────────────────────────────────

	@Test
	void supportManagesClientsButDoesNotCloseThem() throws Exception {
		User support = user(Role.SUPPORT);
		getAs(support, "/api/admin/clients").andExpect(status().isOk());
		String clientId = read(postAs(support, "/api/admin/clients", "{\"account\":" + newAccount("c@example.com") + "}")
			.andExpect(status().isCreated()), "$.data.id");
		postAs(support, "/api/admin/clients/" + clientId + "/suspend", null).andExpect(status().isOk());
		deleteAs(support, "/api/admin/clients/" + clientId).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ACCOUNTS_CLOSE"));
		getAs(support, "/api/admin/stats").andExpect(status().isForbidden());
	}

	@Test
	void adminDataReadsButNeverWrites() throws Exception {
		User data = user(Role.ADMIN_DATA);
		getAs(data, "/api/admin/clients").andExpect(status().isOk());
		getAs(data, "/api/admin/stats").andExpect(status().isOk());
		postAs(data, "/api/admin/clients", "{\"account\":" + newAccount("c@example.com") + "}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ACCOUNTS_EDIT"));
		getAs(data, "/api/account/permissions").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.staff").value(true))
			.andExpect(jsonPath("$.data.level").doesNotExist());
	}

	@Test
	void marketplaceAccountsHaveNoPermissions() throws Exception {
		getAs(user(Role.CLIENT), "/api/account/permissions").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.staff").value(false))
			.andExpect(jsonPath("$.data.permissions").isEmpty());
		getAs(null, "/api/account/permissions").andExpect(status().isUnauthorized());
	}

	// ── Audit ────────────────────────────────────────────────────────────────

	@Test
	void everyStaffChangeIsAudited() throws Exception {
		User superAdmin = user(Role.SUPER_ADMIN);
		User admin = user(Role.ADMIN);
		String created = read(postAs(superAdmin, "/api/admin/staff", create(Role.ADMIN_DATA, "d@example.com"))
			.andExpect(status().isCreated()), "$.data.id");
		putAs(superAdmin, "/api/admin/staff/" + admin.getId() + "/permissions", matrix(List.of("DATA_STAFF_EDIT"), List.of()))
			.andExpect(status().isOk());
		postAs(superAdmin, "/api/admin/staff/" + admin.getId() + "/suspend", "{\"reason\":\"holiday\"}")
			.andExpect(status().isOk());
		postAs(superAdmin, "/api/admin/staff/" + superAdmin.getId() + "/suspend", null)
			.andExpect(status().isForbidden());
		getAs(superAdmin, "/api/admin/staff").andExpect(status().isOk());

		getAs(superAdmin, "/api/admin/audit").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(3))
			.andExpect(jsonPath("$.data[0].route").value("/api/admin/staff/{id}/suspend"))
			.andExpect(jsonPath("$.data[0].method").value("POST"))
			.andExpect(jsonPath("$.data[0].targetId").value(admin.getId()))
			.andExpect(jsonPath("$.data[0].actor.id").value(superAdmin.getId()))
			.andExpect(jsonPath("$.data[0].actor.role").value("SUPER_ADMIN"))
			.andExpect(jsonPath("$.data[0].permissions[0]").value("ADMIN_STAFF_SUSPEND"))
			.andExpect(jsonPath("$.data[1].details.after.grants[0]").value("DATA_STAFF_EDIT"))
			.andExpect(jsonPath("$.data[2].details.createdUserId").value(created));
		getAs(superAdmin, "/api/admin/audit?targetId=" + admin.getId()).andExpect(jsonPath("$.meta.total").value(2));
		getAs(superAdmin, "/api/admin/audit?actorUserId=" + admin.getId()).andExpect(jsonPath("$.meta.total").value(0));
		getAs(user(Role.ADMIN), "/api/admin/audit").andExpect(status().isForbidden());
	}
}
