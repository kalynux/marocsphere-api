package ma.marocsphere.modules.artisans.dto;

import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.cooperatives.dto.CooperativeSummary;
import ma.marocsphere.modules.users.models.User;

/**
 * An artisan as the marketplace shows them. Never the email, phone, pick-up address or any
 * account detail. {@code visitPoint}: null unless the artisan agreed to show it.
 */
public record PublicArtisanResponse(
		String id,
		String firstName,
		String lastName,
		Craft craftCategory,
		String bio,
		String city,
		CooperativeSummary cooperative,
		boolean exportEligible,
		VisitPoint.Public visitPoint,
		double ratingAverage,
		int ratingCount) {

	public static PublicArtisanResponse of(Artisan a, User user, CooperativeSummary cooperative) {
		return new PublicArtisanResponse(a.getId(), user == null ? null : user.getFirstName(),
				user == null ? null : user.getLastName(), a.getCraftCategory(), a.getBio(), a.getCity(), cooperative,
				a.isExportEligible(), VisitPoint.shown(a.getVisitPoint()), a.getRatingAverage(), a.getRatingCount());
	}
}
