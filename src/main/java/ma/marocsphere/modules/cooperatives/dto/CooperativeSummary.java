package ma.marocsphere.modules.cooperatives.dto;

import ma.marocsphere.modules.cooperatives.models.Cooperative;

/** A cooperative as the public sees it: the sign-up search, and on artisan profiles. {@code hasPage}: it can be opened (D-211). */
public record CooperativeSummary(String id, String name, String city, boolean hasPage) {

	public static CooperativeSummary of(Cooperative c) {
		return c == null ? null : new CooperativeSummary(c.getId(), c.getName(), c.getCity(), c.isPublished());
	}
}
