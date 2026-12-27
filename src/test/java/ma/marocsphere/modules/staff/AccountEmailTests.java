package ma.marocsphere.modules.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.staff.repositories.AuditRepository;
import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.ApiTest;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

/** The "undeliverable" mark of an address, as staff see it and remove it (launch plan P1.1, D-79). */
class AccountEmailTests extends ApiTest {

	static final Instant SINCE = Instant.parse("2026-12-20T10:00:00Z");

	@Autowired
	UserService accounts;

	@Autowired
	AuditRepository audit;

	User marked(Role role) {
		User u = user(role);
		accounts.markEmailUndeliverable(u.getEmail(), UndeliverableReason.ADDRESS_REFUSED, SINCE);
		return u;
	}

	static String path(String userId) {
		return "/api/admin/accounts/" + userId + "/email-undeliverable";
	}

	boolean isMarked(User u) {
		return accounts.isEmailUndeliverable(u.getEmail());
	}

	@ParameterizedTest
	@EnumSource(value = Role.class, names = { "CLIENT", "ARTISAN", "GUIDE", "DMC" })
	void whoeverMayEditTheAccountRemovesTheMark(Role role) throws Exception {
		User target = marked(role);
		User agent = user(Role.SUPPORT);
		deleteAs(agent, path(target.getId())).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userId").value(target.getId()))
			.andExpect(jsonPath("$.data.emailUndeliverableAt").isEmpty())
			.andExpect(jsonPath("$.data.emailUndeliverableReason").isEmpty());
		assertThat(isMarked(target)).isFalse();
		assertThat(audit.findAll()).anySatisfy(e -> {
			assertThat(e.getActorUserId()).isEqualTo(agent.getId());
			assertThat(e.getRoute()).contains("email-undeliverable");
			assertThat(e.getTargetId()).as("found by the account in the audit log").isEqualTo(target.getId());
		});
		deleteAs(agent, path(target.getId())).andExpect(status().isOk());
	}

	@ParameterizedTest
	@EnumSource(value = Role.class, names = { "CLIENT", "ARTISAN", "GUIDE" })
	void theMarketplaceMayNot(Role role) throws Exception {
		User target = marked(role);
		deleteAs(target, path(target.getId())).andExpect(status().isForbidden());
		deleteAs(null, path(target.getId())).andExpect(status().isUnauthorized());
		assertThat(isMarked(target)).isTrue();
	}

	@Test
	void theDataTeamOnlyReads() throws Exception {
		User target = marked(Role.CLIENT);
		deleteAs(user(Role.ADMIN_DATA), path(target.getId())).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ACCOUNTS_EDIT"));
		assertThat(isMarked(target)).isTrue();
	}

	@Test
	void aStaffAccountFollowsTheRuleOfItsLevel() throws Exception {
		User agent = marked(Role.SUPPORT);
		User admin = marked(Role.ADMIN);
		deleteAs(user(Role.SUPPORT), path(agent.getId())).andExpect(status().isForbidden());
		deleteAs(user(Role.ADMIN), path(agent.getId())).andExpect(status().isOk());
		deleteAs(user(Role.ADMIN), path(admin.getId())).andExpect(status().isForbidden());
		deleteAs(admin, path(admin.getId())).andExpect(status().isForbidden());
		deleteAs(user(Role.SUPER_ADMIN), path(admin.getId())).andExpect(status().isOk());
		assertThat(isMarked(agent)).isFalse();
		assertThat(isMarked(admin)).isFalse();
	}

	@Test
	void anUnknownOrClosedAccountIsRefused() throws Exception {
		User support = user(Role.SUPPORT);
		deleteAs(support, path(new ObjectId().toHexString())).andExpect(status().isNotFound());
		deleteAs(support, path("not-an-id")).andExpect(status().isNotFound());
		User closed = marked(Role.CLIENT);
		accounts.closeAndAnonymise(closed.getId());
		deleteAs(support, path(closed.getId())).andExpect(jsonPath("$.error.code").value("ACCOUNT_CLOSED"));
	}

	@Test
	void theAccountPageShowsTheMark() throws Exception {
		User admin = marked(Role.ADMIN);
		getAs(user(Role.SUPER_ADMIN), "/api/admin/staff/" + admin.getId()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.account.emailUndeliverableAt").value("2026-12-20T10:00:00Z"))
			.andExpect(jsonPath("$.data.account.emailUndeliverableReason").value("ADDRESS_REFUSED"));
	}

	// ── The address confirmed by hand (launch plan P1.4, D-84) ───────────────

	static String confirmPath(String userId) {
		return "/api/admin/accounts/" + userId + "/email-verified";
	}

	User unconfirmed(Role role) {
		User u = user(role);
		u.setEmailVerifiedAt(null);
		return users.save(u);
	}

	boolean isConfirmed(User u) {
		return users.findById(u.getId()).orElseThrow().getEmailVerifiedAt() != null;
	}

	@ParameterizedTest
	@EnumSource(value = Role.class, names = { "CLIENT", "ARTISAN", "GUIDE" })
	void whoeverMayEditTheAccountConfirmsTheAddress(Role role) throws Exception {
		User target = unconfirmed(role);
		User agent = user(Role.SUPPORT);
		String since = read(putAs(agent, confirmPath(target.getId()), null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userId").value(target.getId()))
			.andExpect(jsonPath("$.data.emailVerifiedAt").isNotEmpty()), "$.data.emailVerifiedAt");
		assertThat(audit.findAll()).anySatisfy(e -> {
			assertThat(e.getActorUserId()).isEqualTo(agent.getId());
			assertThat(e.getRoute()).contains("email-verified");
			assertThat(e.getTargetId()).isEqualTo(target.getId());
		});
		putAs(agent, confirmPath(target.getId()), null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.emailVerifiedAt").value(since));
	}

	@Test
	void nobodyElseConfirmsAnAddressByHand() throws Exception {
		User target = unconfirmed(Role.CLIENT);
		putAs(null, confirmPath(target.getId()), null).andExpect(status().isUnauthorized());
		putAs(target, confirmPath(target.getId()), null).andExpect(status().isForbidden());
		putAs(user(Role.ADMIN_DATA), confirmPath(target.getId()), null).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.details.permission").value("ACCOUNTS_EDIT"));
		assertThat(isConfirmed(target)).isFalse();

		User support = user(Role.SUPPORT);
		putAs(support, confirmPath(new ObjectId().toHexString()), null).andExpect(status().isNotFound());
		accounts.closeAndAnonymise(target.getId());
		putAs(support, confirmPath(target.getId()), null).andExpect(jsonPath("$.error.code").value("ACCOUNT_CLOSED"));
		assertThat(isConfirmed(target)).isFalse();
	}
}
