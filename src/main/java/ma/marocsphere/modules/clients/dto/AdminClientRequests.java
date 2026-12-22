package ma.marocsphere.modules.clients.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.NewAccountFields;

/** Bodies of the admin client endpoints. A client profile has nothing of its own to edit yet. */
public final class AdminClientRequests {

	private AdminClientRequests() {
	}

	/** {@code POST /api/admin/clients}. */
	public record Create(@NotNull(message = "account is required") @Valid NewAccountFields account) {
	}

	/** {@code PUT /api/admin/clients/{id}}. */
	public record Update(@NotNull(message = "account is required") @Valid AccountFields account) {
	}
}
