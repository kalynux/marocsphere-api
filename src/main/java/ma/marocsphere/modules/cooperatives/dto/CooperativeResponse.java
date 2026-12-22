package ma.marocsphere.modules.cooperatives.dto;

import java.time.Instant;

import ma.marocsphere.modules.cooperatives.models.Cooperative;

/**
 * A cooperative as the admins see it. {@code createdByUserId} is set when an artisan created it
 * at sign-up (D-37): those are the ones to review for duplicates.
 */
public record CooperativeResponse(String id, String name, String city, String createdByUserId, long artisanCount,
		Instant createdAt) {

	public static CooperativeResponse of(Cooperative c, long artisanCount) {
		return new CooperativeResponse(c.getId(), c.getName(), c.getCity(), c.getCreatedByUserId(), artisanCount,
				c.getCreatedAt());
	}
}
