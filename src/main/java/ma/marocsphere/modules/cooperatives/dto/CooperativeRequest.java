package ma.marocsphere.modules.cooperatives.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Admin create / edit of a cooperative. */
public record CooperativeRequest(
		@NotBlank(message = "Name is required") @Size(max = 120, message = "Name is too long") String name,
		@Size(max = 80, message = "City is too long") String city) {
}
