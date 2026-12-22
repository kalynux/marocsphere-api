package ma.marocsphere.modules.dmcs.dto;

import java.time.Instant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.dmcs.models.Dmc;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.AccountSummary;
import ma.marocsphere.modules.users.dto.NewAccountFields;
import ma.marocsphere.modules.users.models.User;

/** Requests and response of {@code /api/admin/dmcs} (inventory #51, #53–#55). */
public final class DmcDtos {

	private DmcDtos() {
	}

	public record Profile(
			@NotBlank(message = "Company name is required") @Size(max = 120, message = "Company name is too long") String companyName,
			@Size(max = 120, message = "Coverage area is too long") String coverageArea) {
	}

	/** The {@code account} takes no password: a DMC cannot sign in yet (D-36). */
	public record Create(
			@NotNull(message = "account is required") @Valid NewAccountFields account,
			@NotNull(message = "profile is required") @Valid Profile profile) {
	}

	public record Update(
			@NotNull(message = "account is required") @Valid AccountFields account,
			@NotNull(message = "profile is required") @Valid Profile profile) {
	}

	public record DmcResponse(String id, AccountSummary account, String companyName, String coverageArea, Instant createdAt) {

		public static DmcResponse of(Dmc dmc, User user) {
			return new DmcResponse(dmc.getId(), AccountSummary.of(user), dmc.getCompanyName(), dmc.getCoverageArea(),
					dmc.getCreatedAt());
		}
	}
}
