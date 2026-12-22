package ma.marocsphere.modules.artisans.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.NewAccountFields;

/**
 * Bodies of the admin artisan endpoints: {@code account} + {@code profile} (the artisan's own
 * fields) + what only an admin sets ({@code dmcId}: the DMC the artisan works with, D-18).
 */
public final class AdminArtisanRequests {

	private AdminArtisanRequests() {
	}

	/** {@code POST /api/admin/artisans} (inventory #22). */
	public record Create(
			@NotNull(message = "account is required") @Valid NewAccountFields account,
			@NotNull(message = "profile is required") @Valid ArtisanProfileRequest profile,
			String dmcId) {
	}

	/** {@code PUT /api/admin/artisans/{id}} (inventory #21, admin part). */
	public record Update(
			@NotNull(message = "account is required") @Valid AccountFields account,
			@NotNull(message = "profile is required") @Valid ArtisanProfileRequest profile,
			String dmcId) {
	}
}
