package ma.marocsphere.core.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** The level rules of docs/ADMIN-PERMISSIONS.md (D-64), without the database. */
class PermissionTests {

	@Test
	void theLevelsAreOrdered() {
		assertThat(Role.DEVELOPER.outranks(Role.SUPER_ADMIN)).isTrue();
		assertThat(Role.SUPER_ADMIN.outranks(Role.ADMIN)).isTrue();
		assertThat(Role.ADMIN.outranks(Role.ADMIN_DATA)).isTrue();
		assertThat(Role.ADMIN_DATA.outranks(Role.SUPPORT)).isTrue();
		assertThat(Role.SUPPORT.outranks(Role.CLIENT)).isTrue();
		assertThat(Role.ADMIN.outranks(Role.ADMIN)).as("nobody outranks their own level").isFalse();
		assertThat(Role.STAFF).containsExactlyInAnyOrder(Role.DEVELOPER, Role.SUPER_ADMIN, Role.ADMIN, Role.ADMIN_DATA,
				Role.SUPPORT);
		assertThat(List.of(Role.CLIENT, Role.ARTISAN, Role.GUIDE, Role.DMC)).noneMatch(Role::isStaff);
	}

	@Test
	void higherLevelsHoldWhatLowerLevelsHold() {
		assertThat(Permission.defaultsFor(Role.ADMIN)).containsAll(Permission.defaultsFor(Role.SUPPORT));
		assertThat(Permission.defaultsFor(Role.SUPER_ADMIN)).containsAll(Permission.defaultsFor(Role.ADMIN));
		assertThat(Permission.defaultsFor(Role.DEVELOPER)).containsExactlyInAnyOrder(Permission.values());
		assertThat(Permission.defaultsFor(Role.CLIENT)).isEmpty();
	}

	@Test
	void theDefaultsMatchTheDocument() {
		assertThat(Permission.defaultsFor(Role.SUPPORT)).contains(Permission.ACCOUNTS_VIEW, Permission.ACCOUNTS_EDIT,
				Permission.ACCOUNTS_SUSPEND, Permission.REVIEWS_MODERATE, Permission.SUPPORT_STAFF_VIEW)
			.doesNotContain(Permission.ACCOUNTS_CLOSE, Permission.GUIDES_CERTIFY, Permission.BOOKINGS_CANCEL,
					Permission.SUPPORT_STAFF_EDIT, Permission.STATS_VIEW);
		assertThat(Permission.defaultsFor(Role.ADMIN)).contains(Permission.ACCOUNTS_CLOSE, Permission.GUIDES_CERTIFY,
				Permission.SUPPORT_STAFF_CLOSE, Permission.ADMIN_STAFF_VIEW, Permission.STATS_VIEW)
			.doesNotContain(Permission.ADMIN_STAFF_EDIT, Permission.DATA_STAFF_EDIT, Permission.PERMISSIONS_MANAGE,
					Permission.AUDIT_VIEW, Permission.SUPER_ADMIN_STAFF_VIEW);
		assertThat(Permission.defaultsFor(Role.SUPER_ADMIN)).contains(Permission.ADMIN_STAFF_CLOSE,
				Permission.DATA_STAFF_EDIT, Permission.SUPER_ADMIN_STAFF_CREATE, Permission.PERMISSIONS_MANAGE,
				Permission.AUDIT_VIEW)
			.doesNotContain(Permission.SUPER_ADMIN_STAFF_MANAGE, Permission.DEVELOPER_STAFF_VIEW);
	}

	@Test
	void everyoneSeesTheCatalogAndAdminsModerateIt() {
		for (Role role : List.of(Role.SUPPORT, Role.ADMIN_DATA)) {
			assertThat(Permission.defaultsFor(role)).contains(Permission.CATALOG_VIEW)
				.doesNotContain(Permission.CATALOG_MODERATE);
		}
		assertThat(Permission.defaultsFor(Role.ADMIN)).contains(Permission.CATALOG_VIEW, Permission.CATALOG_MODERATE);
		assertThat(Permission.CATALOG_MODERATE.isGrantableTo(Role.SUPPORT)).isTrue();
		assertThat(Permission.CATALOG_MODERATE.isGrantableTo(Role.ADMIN_DATA)).isFalse();
	}

	@Test
	void supportHandlesReportsAndTheDataTeamReadsNoPrivateMessage() {
		assertThat(Permission.defaultsFor(Role.SUPPORT)).contains(Permission.REPORTS_VIEW, Permission.REPORTS_HANDLE,
				Permission.REPORTED_CONVERSATIONS_VIEW);
		assertThat(Permission.defaultsFor(Role.ADMIN_DATA)).contains(Permission.REPORTS_VIEW)
			.doesNotContain(Permission.REPORTS_HANDLE, Permission.REPORTED_CONVERSATIONS_VIEW);
	}

	@Test
	void supportLooksAfterThePostsAndAdminsKeepTheGroups() {
		assertThat(Permission.defaultsFor(Role.SUPPORT)).contains(Permission.COMMUNITY_VIEW, Permission.COMMUNITY_MODERATE)
			.doesNotContain(Permission.COMMUNITY_GROUPS_EDIT);
		assertThat(Permission.defaultsFor(Role.ADMIN)).contains(Permission.COMMUNITY_GROUPS_EDIT);
		assertThat(Permission.defaultsFor(Role.ADMIN_DATA)).contains(Permission.COMMUNITY_VIEW)
			.doesNotContain(Permission.COMMUNITY_MODERATE);
	}

	@Test
	void supportFollowsOrdersAndAdminsCancelAndRefundThem() {
		assertThat(Permission.defaultsFor(Role.SUPPORT)).contains(Permission.ORDERS_VIEW, Permission.SHIPMENTS_MANAGE)
			.doesNotContain(Permission.ORDERS_CANCEL, Permission.ORDERS_REFUND);
		assertThat(Permission.defaultsFor(Role.ADMIN)).contains(Permission.ORDERS_CANCEL, Permission.ORDERS_REFUND);
		assertThat(Permission.defaultsFor(Role.ADMIN_DATA)).contains(Permission.ORDERS_VIEW)
			.doesNotContain(Permission.ORDERS_CANCEL, Permission.ORDERS_REFUND, Permission.SHIPMENTS_MANAGE);
		assertThat(Permission.ORDERS_REFUND.isGrantableTo(Role.SUPPORT)).isTrue();
	}

	@Test
	void moneyIsReadByAdminsAndDataPaidOutBySuperAdmins() {
		assertThat(Permission.defaultsFor(Role.SUPPORT)).doesNotContain(Permission.PAYMENTS_VIEW,
				Permission.BOOKINGS_REFUND, Permission.EARNINGS_VIEW, Permission.PAYOUTS_VIEW);
		assertThat(Permission.defaultsFor(Role.ADMIN)).contains(Permission.PAYMENTS_VIEW, Permission.BOOKINGS_REFUND,
				Permission.EARNINGS_VIEW, Permission.PAYOUTS_VIEW)
			.doesNotContain(Permission.PAYOUTS_MANAGE);
		assertThat(Permission.defaultsFor(Role.ADMIN_DATA)).contains(Permission.PAYMENTS_VIEW, Permission.EARNINGS_VIEW,
				Permission.PAYOUTS_VIEW)
			.doesNotContain(Permission.BOOKINGS_REFUND);
		assertThat(Permission.defaultsFor(Role.SUPER_ADMIN)).contains(Permission.PAYOUTS_MANAGE);
		assertThat(Permission.PAYOUTS_MANAGE.isGrantableTo(Role.ADMIN)).isTrue();
		assertThat(Permission.PAYOUTS_MANAGE.isGrantableTo(Role.SUPPORT)).isFalse();
	}

	@Test
	void adminDataOnlyReads() {
		Set<Permission> data = Permission.defaultsFor(Role.ADMIN_DATA);
		assertThat(data).isNotEmpty().noneMatch(Permission::write)
			.contains(Permission.STATS_VIEW, Permission.PRICING_VIEW, Permission.ACCOUNTS_VIEW);
		assertThat(EnumSet.allOf(Permission.class)).filteredOn(Permission::write)
			.noneMatch(p -> p.isGrantableTo(Role.ADMIN_DATA));
	}

	@Test
	void grantsStopAtTheCeiling() {
		assertThat(Permission.GUIDES_CERTIFY.isGrantableTo(Role.SUPPORT)).isTrue();
		assertThat(Permission.DATA_STAFF_EDIT.isGrantableTo(Role.ADMIN)).isTrue();
		assertThat(Permission.DATA_STAFF_EDIT.isGrantableTo(Role.SUPPORT)).isFalse();
		assertThat(Permission.ADMIN_STAFF_EDIT.isGrantableTo(Role.ADMIN)).isFalse();
		assertThat(Permission.PERMISSIONS_MANAGE.isGrantableTo(Role.ADMIN)).isFalse();
		assertThat(Permission.SUPER_ADMIN_STAFF_MANAGE.isGrantableTo(Role.SUPER_ADMIN)).isFalse();
		assertThat(EnumSet.allOf(Permission.class)).noneMatch(p -> p.isGrantableTo(Role.DEVELOPER))
			.noneMatch(p -> p.isGrantableTo(Role.CLIENT));
	}

	@Test
	void theMatrixIsDefaultsPlusGrantsMinusRevocations() {
		Set<Permission> admin = PermissionMatrix.effective(Role.ADMIN,
				List.of("DATA_STAFF_EDIT", "PERMISSIONS_MANAGE", "NO_SUCH_CODE"), List.of("ACCOUNTS_CLOSE"));
		assertThat(admin).contains(Permission.DATA_STAFF_EDIT)
			.as("above the ceiling: ignored").doesNotContain(Permission.PERMISSIONS_MANAGE)
			.doesNotContain(Permission.ACCOUNTS_CLOSE)
			.contains(Permission.ACCOUNTS_VIEW);
		assertThat(PermissionMatrix.effective(Role.DEVELOPER, List.of(), List.of("AUDIT_VIEW")))
			.as("a developer's matrix cannot be cut").containsExactlyInAnyOrder(Permission.values());
		assertThat(PermissionMatrix.effective(Role.CLIENT, List.of("ACCOUNTS_VIEW"), List.of())).isEmpty();
	}
}
