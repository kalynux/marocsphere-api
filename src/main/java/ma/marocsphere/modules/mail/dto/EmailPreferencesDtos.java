package ma.marocsphere.modules.mail.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.User;

/** The switches of the mails (D-78): true, the mails are sent. */
public final class EmailPreferencesDtos {

	private EmailPreferencesDtos() {
	}

	/** Both, always: a missing one is refused rather than guessed. */
	public record Request(
			@NotNull(message = "reviews is required") Boolean reviews,
			@NotNull(message = "messages is required") Boolean messages) {
	}

	public record View(boolean reviews, boolean messages) {

		public static View of(User user) {
			return new View(user.receives(EmailTopic.REVIEWS), user.receives(EmailTopic.MESSAGES));
		}
	}

	/** The two values of a mail's link, as they are. */
	public record StopRequest(
			@NotNull(message = "kind is required") EmailTopic kind,
			@NotBlank(message = "token is required") @Size(max = 200, message = "token is too long") String token) {
	}

	public record Stopped(EmailTopic kind) {
	}
}
