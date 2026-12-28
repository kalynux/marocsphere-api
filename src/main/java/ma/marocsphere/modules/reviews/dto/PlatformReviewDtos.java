package ma.marocsphere.modules.reviews.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.reviews.models.PlatformReview;

/** What the platform review endpoints read and answer (3.6). */
public final class PlatformReviewDtos {

	private PlatformReviewDtos() {
	}

	public record WriteRequest(
			@NotNull(message = "rating is required")
			@Min(value = 1, message = "rating is 1 to 5") @Max(value = 5, message = "rating is 1 to 5") Integer rating,
			@NotBlank(message = "comment is required")
			@Size(max = ReviewDtos.COMMENT_MAX, message = "comment has at most 2000 characters") String comment) {
	}

	public record RejectRequest(@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	/** {@code ask}: the site asks this client to review MarocSphere now. */
	public record Prompt(boolean ask) {
	}

	/** On the site: approved reviews only. {@code authorName} is "first name + initial". */
	public record PublicView(String id, int rating, String comment, String authorName, Role role, Instant createdAt) {
	}

	/** The author's own review, with where moderation stands. */
	public record OwnView(String id, int rating, String comment, PlatformReview.Status status, String rejectionReason,
			Instant createdAt, Instant updatedAt) {
	}

	public record AdminView(String id, String userId, String authorName, String email, Role role, int rating,
			String comment, PlatformReview.Status status, Instant moderatedAt, String moderatedBy,
			String rejectionReason, Instant createdAt, Instant updatedAt) {
	}
}
