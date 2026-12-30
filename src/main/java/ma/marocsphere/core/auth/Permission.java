package ma.marocsphere.core.auth;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Every staff action (3.10, D-64, D-65). The table in {@code docs/ADMIN-PERMISSIONS.md} is this
 * enum: change both together ({@code PermissionTests} checks the defaults).
 *
 * <p>{@code defaultFrom}: the lowest level holding it out of the box; every level above holds it
 * too. {@code data}: ADMIN_DATA holds it by default. {@code ceiling}: the lowest level it can be
 * granted to, so a grant never gives power over one's own level or above. {@code write}: it
 * changes something, so ADMIN_DATA can never hold it.
 */
public enum Permission {

	// ── Marketplace accounts ──
	ACCOUNTS_VIEW(Group.ACCOUNTS, Role.SUPPORT, true, Role.SUPPORT, false),
	ACCOUNTS_EDIT(Group.ACCOUNTS, Role.SUPPORT, false, Role.SUPPORT, true),
	ACCOUNTS_SUSPEND(Group.ACCOUNTS, Role.SUPPORT, false, Role.SUPPORT, true),
	ACCOUNTS_CLOSE(Group.ACCOUNTS, Role.ADMIN, false, Role.SUPPORT, true),
	GUIDES_CERTIFY(Group.ACCOUNTS, Role.ADMIN, false, Role.SUPPORT, true),

	// ── Staff accounts ──
	SUPPORT_STAFF_VIEW(Group.STAFF, Role.SUPPORT, true, Role.SUPPORT, false),
	SUPPORT_STAFF_EDIT(Group.STAFF, Role.ADMIN, false, Role.ADMIN, true),
	SUPPORT_STAFF_SUSPEND(Group.STAFF, Role.ADMIN, false, Role.ADMIN, true),
	SUPPORT_STAFF_CLOSE(Group.STAFF, Role.ADMIN, false, Role.ADMIN, true),
	DATA_STAFF_VIEW(Group.STAFF, Role.SUPER_ADMIN, false, Role.ADMIN, false),
	DATA_STAFF_EDIT(Group.STAFF, Role.SUPER_ADMIN, false, Role.ADMIN, true),
	DATA_STAFF_SUSPEND(Group.STAFF, Role.SUPER_ADMIN, false, Role.ADMIN, true),
	DATA_STAFF_CLOSE(Group.STAFF, Role.SUPER_ADMIN, false, Role.ADMIN, true),
	ADMIN_STAFF_VIEW(Group.STAFF, Role.ADMIN, false, Role.ADMIN, false),
	ADMIN_STAFF_EDIT(Group.STAFF, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, true),
	ADMIN_STAFF_SUSPEND(Group.STAFF, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, true),
	ADMIN_STAFF_CLOSE(Group.STAFF, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, true),
	SUPER_ADMIN_STAFF_VIEW(Group.STAFF, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, false),
	SUPER_ADMIN_STAFF_CREATE(Group.STAFF, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, true),
	SUPER_ADMIN_STAFF_MANAGE(Group.STAFF, Role.DEVELOPER, false, Role.DEVELOPER, true),
	DEVELOPER_STAFF_VIEW(Group.STAFF, Role.DEVELOPER, false, Role.DEVELOPER, false),

	// ── Permissions and audit ──
	PERMISSIONS_VIEW(Group.GOVERNANCE, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, false),
	PERMISSIONS_MANAGE(Group.GOVERNANCE, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, true),
	AUDIT_VIEW(Group.GOVERNANCE, Role.SUPER_ADMIN, false, Role.SUPER_ADMIN, false),

	// ── Bookings and reviews ──
	BOOKINGS_VIEW(Group.OPERATIONS, Role.SUPPORT, true, Role.SUPPORT, false),
	BOOKINGS_CANCEL(Group.OPERATIONS, Role.ADMIN, false, Role.SUPPORT, true),
	REVIEWS_VIEW(Group.OPERATIONS, Role.SUPPORT, true, Role.SUPPORT, false),
	REVIEWS_MODERATE(Group.OPERATIONS, Role.SUPPORT, false, Role.SUPPORT, true),

	// ── Reports (P3.4, D-94) ──
	REPORTS_VIEW(Group.OPERATIONS, Role.SUPPORT, true, Role.SUPPORT, false),
	REPORTS_HANDLE(Group.OPERATIONS, Role.SUPPORT, false, Role.SUPPORT, true),
	/** Private messages: not the data team's by default. */
	REPORTED_CONVERSATIONS_VIEW(Group.OPERATIONS, Role.SUPPORT, false, Role.SUPPORT, false),

	// ── Community (P6.1, D-103) ──
	COMMUNITY_VIEW(Group.OPERATIONS, Role.SUPPORT, true, Role.SUPPORT, false),
	COMMUNITY_MODERATE(Group.OPERATIONS, Role.SUPPORT, false, Role.SUPPORT, true),

	// ── Products and experiences (P1.9, D-80) ──
	CATALOG_VIEW(Group.OPERATIONS, Role.SUPPORT, true, Role.SUPPORT, false),
	CATALOG_MODERATE(Group.OPERATIONS, Role.ADMIN, false, Role.SUPPORT, true),

	// ── Orders and shipping (3.13, D-68) ──
	ORDERS_VIEW(Group.OPERATIONS, Role.SUPPORT, true, Role.SUPPORT, false),
	ORDERS_CANCEL(Group.OPERATIONS, Role.ADMIN, false, Role.SUPPORT, true),
	SHIPMENTS_MANAGE(Group.OPERATIONS, Role.SUPPORT, false, Role.SUPPORT, true),
	PLATFORM_REVIEWS_MODERATE(Group.OPERATIONS, Role.ADMIN, false, Role.SUPPORT, true),

	// ── Money (3.12, D-67) ──
	PAYMENTS_VIEW(Group.FINANCE, Role.ADMIN, true, Role.SUPPORT, false),
	BOOKINGS_REFUND(Group.FINANCE, Role.ADMIN, false, Role.SUPPORT, true),
	ORDERS_REFUND(Group.FINANCE, Role.ADMIN, false, Role.SUPPORT, true),
	EARNINGS_VIEW(Group.FINANCE, Role.ADMIN, true, Role.SUPPORT, false),
	PAYOUTS_VIEW(Group.FINANCE, Role.ADMIN, true, Role.SUPPORT, false),
	PAYOUTS_MANAGE(Group.FINANCE, Role.SUPER_ADMIN, false, Role.ADMIN, true),

	// ── Content ──
	LANDMARKS_VIEW(Group.CONTENT, Role.SUPPORT, true, Role.SUPPORT, false),
	LANDMARKS_EDIT(Group.CONTENT, Role.ADMIN, false, Role.SUPPORT, true),
	LANDMARKS_IMPORT(Group.CONTENT, Role.ADMIN, false, Role.SUPPORT, true),
	COOPERATIVES_VIEW(Group.CONTENT, Role.SUPPORT, true, Role.SUPPORT, false),
	COOPERATIVES_EDIT(Group.CONTENT, Role.ADMIN, false, Role.SUPPORT, true),
	COMMUNITY_GROUPS_EDIT(Group.CONTENT, Role.ADMIN, false, Role.SUPPORT, true),

	// ── Analytics ──
	STATS_VIEW(Group.ANALYTICS, Role.ADMIN, true, Role.SUPPORT, false),
	PRICING_VIEW(Group.ANALYTICS, Role.ADMIN, true, Role.SUPPORT, false);

	public enum Group {
		ACCOUNTS, STAFF, GOVERNANCE, OPERATIONS, FINANCE, CONTENT, ANALYTICS
	}

	private final Group group;
	private final Role defaultFrom;
	private final boolean data;
	private final Role ceiling;
	private final boolean write;

	Permission(Group group, Role defaultFrom, boolean data, Role ceiling, boolean write) {
		this.group = group;
		this.defaultFrom = defaultFrom;
		this.data = data;
		this.ceiling = ceiling;
		this.write = write;
	}

	public Group group() {
		return group;
	}

	public boolean write() {
		return write;
	}

	/** Out of the box, before any grant or revocation. */
	public boolean isDefaultFor(Role role) {
		if (role == Role.DEVELOPER) {
			return true;
		}
		if (role == Role.ADMIN_DATA) {
			return data;
		}
		return role.isStaff() && role.rank() <= defaultFrom.rank();
	}

	/** Whether a SUPER_ADMIN (or DEVELOPER) may give it to someone with this role. */
	public boolean isGrantableTo(Role role) {
		if (!role.isStaff() || role == Role.DEVELOPER) {
			return false;
		}
		if (role == Role.ADMIN_DATA && write) {
			return false;
		}
		return role.rank() <= ceiling.rank();
	}

	public static Set<Permission> defaultsFor(Role role) {
		EnumSet<Permission> out = EnumSet.noneOf(Permission.class);
		for (Permission p : values()) {
			if (p.isDefaultFor(role)) {
				out.add(p);
			}
		}
		return out;
	}

	public static Optional<Permission> of(String code) {
		return Arrays.stream(values()).filter(p -> p.name().equals(code)).findFirst();
	}
}
