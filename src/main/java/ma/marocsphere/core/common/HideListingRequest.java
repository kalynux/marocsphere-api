package ma.marocsphere.core.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Why staff hide a product or an experience (P1.9): its artisan or guide reads it as written. */
public record HideListingRequest(
		@NotBlank(message = "Say why: the artisan or guide reads it")
		@Size(max = 500, message = "reason has at most 500 characters") String reason) {
}
