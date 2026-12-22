package ma.marocsphere.modules.support.dto;

import java.time.Instant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.support.models.SupportAgent;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.AccountSummary;
import ma.marocsphere.modules.users.dto.NewAccountFields;
import ma.marocsphere.modules.users.models.User;

/** Requests and response of {@code /api/admin/support-agents} (3.7, inventory #151, #153–#155). */
public final class SupportAgentDtos {

	private SupportAgentDtos() {
	}

	public record Profile(
			@Size(max = 120, message = "Specialty is too long") String specialty,
			@Size(max = 120, message = "Coverage area is too long") String coverageArea) {
	}

	/** The {@code account} needs a first password: the agent signs in (D-51). */
	public record Create(
			@NotNull(message = "account is required") @Valid NewAccountFields account,
			@Valid Profile profile) {
	}

	public record Update(
			@NotNull(message = "account is required") @Valid AccountFields account,
			@Valid Profile profile) {
	}

	public record SupportAgentResponse(String id, AccountSummary account, String specialty, String coverageArea,
			Instant createdAt) {

		public static SupportAgentResponse of(SupportAgent agent, User user) {
			return new SupportAgentResponse(agent.getId(), AccountSummary.of(user), agent.getSpecialty(),
					agent.getCoverageArea(), agent.getCreatedAt());
		}
	}
}
