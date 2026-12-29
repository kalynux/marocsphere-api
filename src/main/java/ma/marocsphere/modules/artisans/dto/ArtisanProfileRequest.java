package ma.marocsphere.modules.artisans.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.common.AddressRequest;
import ma.marocsphere.modules.artisans.models.Craft;

/**
 * An artisan's profile as it is edited: by the artisan ({@code PUT /api/artisan/me}) or as the
 * {@code profile} part of the admin create / edit. A PUT replaces every field: an absent optional
 * field is cleared.
 *
 * <p>Cooperative, as at sign-up (D-37): {@code cooperativeId} from the search, or
 * {@code cooperativeName} (found or created), or neither (independent). Not both.
 * {@code pickupAddress} must be in Morocco: the carrier collects there (ADR-002 D-5).
 */
public record ArtisanProfileRequest(
		@NotNull(message = "Craft is required") Craft craftCategory,
		@Size(max = 2000, message = "Bio is at most 2000 characters") String bio,
		@Size(max = 80, message = "City is too long") String city,
		String cooperativeId,
		@Size(max = 120, message = "Cooperative name is too long") String cooperativeName,
		Boolean exportEligible,
		@Valid AddressRequest pickupAddress) {
}
