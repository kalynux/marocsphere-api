package ma.marocsphere.modules.artisans.dto;

import java.time.Instant;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.cooperatives.dto.CooperativeSummary;
import ma.marocsphere.modules.users.dto.AccountSummary;

/** An artisan as they see themselves and as the admins see them. */
public record ArtisanResponse(
		String id,
		AccountSummary account,
		Craft craftCategory,
		String bio,
		String city,
		CooperativeSummary cooperative,
		boolean independent,
		boolean exportEligible,
		Address pickupAddress,
		VisitPoint visitPoint,
		String dmcId,
		double ratingAverage,
		int ratingCount,
		Instant createdAt) {

	public static ArtisanResponse of(Artisan a, AccountSummary account, CooperativeSummary cooperative) {
		return new ArtisanResponse(a.getId(), account, a.getCraftCategory(), a.getBio(), a.getCity(), cooperative,
				a.isIndependent(), a.isExportEligible(), a.getPickupAddress(), a.getVisitPoint(), a.getDmcId(),
				a.getRatingAverage(), a.getRatingCount(), a.getCreatedAt());
	}
}
