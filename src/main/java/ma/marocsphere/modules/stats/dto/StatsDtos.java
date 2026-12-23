package ma.marocsphere.modules.stats.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;

/** What {@code GET /api/admin/stats} answers (3.10, inventory #2, D-65). */
public final class StatsDtos {

	private StatsDtos() {
	}

	/** Accounts of one role, closed ones left out. {@code newLast30Days}: created in the last 30 days. */
	public record RoleCount(Role role, long total, long enabled, long suspended, long newLast30Days) {
	}

	/** What the public can see right now. */
	public record Marketplace(long artisansListed, long guidesCertified, long guidesListed, long productsPublished,
			long experiencesPublished, long landmarks, long cooperatives) {
	}

	/** {@code byStatus}: every status, 0 included. */
	public record Bookings(long total, Map<String, Long> byStatus) {
	}

	/** One bar of a chart: the value and how many. */
	public record Count(String key, long count) {
	}

	/** The dashboards' charts, at most 10 bars each, the largest first. */
	public record Breakdowns(List<Count> guideLanguages, List<Count> artisanCrafts, List<Count> clientNationalities,
			List<Count> productCategories, List<Count> experienceCategories) {
	}

	public record Stats(Instant generatedAt, List<RoleCount> accounts, Marketplace marketplace, Bookings bookings,
			Breakdowns breakdowns) {
	}
}
