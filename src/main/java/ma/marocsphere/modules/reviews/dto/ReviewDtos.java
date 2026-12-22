package ma.marocsphere.modules.reviews.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.bookings.models.ProviderType;

/** What the review endpoints read and answer (3.6). */
public final class ReviewDtos {

	private ReviewDtos() {
	}

	public static final int COMMENT_MAX = 2000;

	// ── Requests ─────────────────────────────────────────────────────────────

	/** Writes the client's review of this artisan or guide, or replaces it. */
	public record WriteRequest(
			@NotNull(message = "targetType is required (ARTISAN or GUIDE)") ProviderType targetType,
			@NotBlank(message = "targetId is required") String targetId,
			@NotNull(message = "rating is required")
			@Min(value = 1, message = "rating is 1 to 5") @Max(value = 5, message = "rating is 1 to 5") Integer rating,
			@Size(max = COMMENT_MAX, message = "comment has at most 2000 characters") String comment) {
	}

	public record HideRequest(@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/** The artisan or guide a review is about. {@code name} is null once their account is closed. */
	public record Target(ProviderType type, String id, String name) {
	}

	/**
	 * A review as everyone sees it. {@code authorName} is "first name + initial" ("Amina B."),
	 * null once the author's account is closed.
	 */
	public record PublicReview(String id, int rating, String comment, String authorName, Instant createdAt,
			Instant updatedAt) {
	}

	/** The client's own review; {@code hidden} when an admin took it down ({@code hiddenReason} says why). */
	public record OwnReview(String id, Target target, int rating, String comment, boolean hidden, String hiddenReason,
			Instant createdAt, Instant updatedAt) {
	}

	/** An artisan or guide the client may review and has not yet: {@code lastBookingEndAt} is their last session. */
	public record ToWrite(Target target, Instant lastBookingEndAt) {
	}

	public record Author(String clientId, String userId, String name, String email) {
	}

	public record AdminReview(String id, Target target, Author author, int rating, String comment, Instant hiddenAt,
			String hiddenReason, String hiddenBy, Instant createdAt, Instant updatedAt) {
	}
}
