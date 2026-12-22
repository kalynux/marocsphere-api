package ma.marocsphere.modules.cooperatives.dto;

import ma.marocsphere.modules.cooperatives.models.Cooperative;

/** A cooperative as the public sees it: the sign-up search, and on artisan profiles. */
public record CooperativeSummary(String id, String name, String city) {

	public static CooperativeSummary of(Cooperative c) {
		return c == null ? null : new CooperativeSummary(c.getId(), c.getName(), c.getCity());
	}
}
