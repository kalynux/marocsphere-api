package ma.marocsphere.modules.community.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.community.models.InterestGroup;
import ma.marocsphere.modules.community.models.PostTagType;

/** The community (P6.1, D-103). */
public final class CommunityDtos {

	public static final int MAX_TEXT = 2000;

	public static final int MAX_TAGS = 5;

	private CommunityDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	/** A draft: a text or a photo is needed only to publish it. */
	public record PostRequest(
			@Size(max = MAX_TEXT, message = "text has at most 2000 characters") String text,
			String groupId,
			@Size(max = MAX_TAGS, message = "At most 5 tags") List<@NotNull @Valid TagRequest> tags) {
	}

	/** {@code id}: the item's; for a trip, the itinerary's own id, not its link. */
	public record TagRequest(
			@NotNull(message = "type is required") PostTagType type,
			@NotBlank(message = "id is required") String id) {
	}

	/** The author of this post is the one to block. */
	public record BlockRequest(@NotBlank(message = "postId is required") String postId) {
	}

	public record HidePostRequest(
			@NotBlank(message = "Say why: the author reads it")
			@Size(max = 500, message = "reason has at most 500 characters") String reason) {
	}

	public record GroupName(
			@NotBlank(message = "The name in French is required") @Size(max = 60, message = "At most 60 characters") String fr,
			@NotBlank(message = "The name in English is required") @Size(max = 60, message = "At most 60 characters") String en,
			@NotBlank(message = "The name in Arabic is required") @Size(max = 60, message = "At most 60 characters") String ar) {

		public InterestGroup.Texts texts() {
			return new InterestGroup.Texts(fr.trim(), en.trim(), ar.trim());
		}
	}

	public record GroupDescription(
			@NotBlank(message = "The description in French is required") @Size(max = 400, message = "At most 400 characters") String fr,
			@NotBlank(message = "The description in English is required") @Size(max = 400, message = "At most 400 characters") String en,
			@NotBlank(message = "The description in Arabic is required") @Size(max = 400, message = "At most 400 characters") String ar) {

		public InterestGroup.Texts texts() {
			return new InterestGroup.Texts(fr.trim(), en.trim(), ar.trim());
		}
	}

	/** The slug is the group's address on the site: chosen once. */
	public record NewGroup(
			@NotBlank(message = "slug is required")
			@Size(max = 60, message = "slug has at most 60 characters")
			@Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "slug is made of small letters, digits and single hyphens")
			String slug,
			@NotNull(message = "name is required") @Valid GroupName name,
			@NotNull(message = "description is required") @Valid GroupDescription description,
			@NotNull(message = "position is required") Integer position) {
	}

	public record GroupChange(
			@NotNull(message = "name is required") @Valid GroupName name,
			@NotNull(message = "description is required") @Valid GroupDescription description,
			@NotNull(message = "position is required") Integer position) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/** {@code name}: "Amina B.", or null when the account has none. Never the account's id. */
	public record Author(String name) {
	}

	public record GroupRef(String id, String slug, InterestGroup.Texts name) {
	}

	/** {@code shareToken}: a trip only, what its page is opened with. */
	public record TagView(PostTagType type, String id, String title, String shareToken) {
	}

	/** {@code liked} and {@code mine} are false for a visitor. */
	public record PostView(String id, String text, List<ImageView> images, Author author, GroupRef group,
			List<TagView> tags, int likeCount, boolean liked, boolean mine, Instant publishedAt) {
	}

	/** {@code reason} is null when the reports hid it ({@code automatic}): staff are to look at it. */
	public record Hidden(Instant at, String reason, boolean automatic) {
	}

	/** The author's own, drafts included. {@code hidden} is null while nobody hid it. */
	public record OwnPost(String id, PublicationStatus status, String text, List<ImageView> images, GroupRef group,
			List<TagView> tags, int likeCount, Hidden hidden, Instant createdAt, Instant publishedAt) {
	}

	public record LikeView(boolean liked, int likeCount) {
	}

	/** {@code cover} is null when staff gave none. {@code joined} is false for a visitor. */
	public record GroupView(String id, String slug, InterestGroup.Texts name, InterestGroup.Texts description,
			ImageView.Sizes cover, long memberCount, long postCount, boolean joined) {
	}

	public record BlockView(String id, String name, Instant createdAt) {
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** {@code clientId}: what the client's page is opened with. */
	public record StaffAuthor(String userId, String clientId, String name, String email, boolean enabled) {
	}

	/** {@code hiddenBy} is null when the reports hid it. */
	public record StaffPost(String id, String text, List<ImageView> images, StaffAuthor author, GroupRef group,
			List<TagView> tags, int likeCount, boolean onSite, Instant hiddenAt, String hiddenReason, String hiddenBy,
			boolean hiddenAutomatically, Instant checkedAt, Instant publishedAt) {
	}

	public record StaffGroup(String id, String slug, InterestGroup.Texts name, InterestGroup.Texts description,
			ImageView.Sizes cover, int position, long memberCount, long postCount, Instant archivedAt, Instant createdAt,
			Instant updatedAt) {
	}
}
