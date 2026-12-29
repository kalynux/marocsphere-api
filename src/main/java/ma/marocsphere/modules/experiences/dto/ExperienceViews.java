package ma.marocsphere.modules.experiences.dto;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.common.FilterChoice;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;

/** What the experience endpoints answer. Built by {@code ExperienceViewer}. */
public final class ExperienceViews {

	private ExperienceViews() {
	}

	/**
	 * The guide's own experience, drafts included. {@code publishProblems} is empty when it can
	 * be published; {@code onMarketplace} says whether visitors see it now (published, not hidden
	 * and the guide listed: certified, available, account enabled); {@code hiddenAt} and
	 * {@code hiddenReason} are set while MarocSphere hides it (D-80).
	 */
	public record OwnExperience(
			String id,
			String title,
			String description,
			ExperienceCategory category,
			String city,
			String meetingPoint,
			Integer durationMinutes,
			List<String> languages,
			List<String> included,
			List<String> notIncluded,
			String program,
			Integer maxParticipants,
			Long pricePerPerson,
			String currency,
			int minNoticeHours,
			PublicationStatus status,
			Instant publishedAt,
			boolean onMarketplace,
			List<String> publishProblems,
			Instant hiddenAt,
			String hiddenReason,
			List<ImageView> images,
			String coverUrl,
			ImageView.Sizes coverSizes,
			int bookingsCount,
			Instant createdAt,
			Instant updatedAt) {
	}

	/** A row of the staff list (P1.9). {@code hiddenBy}: the staff member's account. */
	public record StaffExperienceRow(
			String id,
			String title,
			ExperienceCategory category,
			String city,
			PublicationStatus status,
			Instant publishedAt,
			boolean onMarketplace,
			boolean guideListed,
			Instant hiddenAt,
			String hiddenReason,
			String hiddenBy,
			Long pricePerPerson,
			String currency,
			String coverUrl,
			ImageView.Sizes coverSizes,
			GuideRef guide,
			Instant createdAt,
			Instant updatedAt) {
	}

	/** Everything staff see of an experience, deleted ones too (P1.9). */
	public record StaffExperience(
			String id,
			String title,
			String description,
			ExperienceCategory category,
			String city,
			String meetingPoint,
			Integer durationMinutes,
			List<String> languages,
			List<String> included,
			List<String> notIncluded,
			String program,
			Integer maxParticipants,
			Long pricePerPerson,
			String currency,
			int minNoticeHours,
			PublicationStatus status,
			Instant publishedAt,
			boolean onMarketplace,
			boolean guideListed,
			Instant hiddenAt,
			String hiddenReason,
			String hiddenBy,
			List<String> publishProblems,
			List<ImageView> images,
			String coverUrl,
			ImageView.Sizes coverSizes,
			GuideRef guide,
			int bookingsCount,
			Instant createdAt,
			Instant updatedAt,
			Instant deletedAt) {
	}

	public record GuideRef(String id, String firstName, String lastName, String city, double ratingAverage,
			int ratingCount) {
	}

	/** What the marketplace's experiences can be filtered by (P2.8, D-88). */
	public record Filters(List<FilterChoice> cities, List<FilterChoice> languages, List<FilterChoice> categories) {
	}

	/** A card in a marketplace list. */
	public record ExperienceCard(
			String id,
			String title,
			ExperienceCategory category,
			String city,
			String coverUrl,
			ImageView.Sizes coverSizes,
			long pricePerPerson,
			String currency,
			int durationMinutes,
			int maxParticipants,
			List<String> languages,
			GuideRef guide,
			Instant publishedAt) {
	}

	/** An experience's public page. */
	public record PublicExperience(
			String id,
			String title,
			String description,
			ExperienceCategory category,
			String city,
			String meetingPoint,
			int durationMinutes,
			List<String> languages,
			List<String> included,
			List<String> notIncluded,
			String program,
			int maxParticipants,
			long pricePerPerson,
			String currency,
			int minNoticeHours,
			List<ImageView> images,
			String coverUrl,
			ImageView.Sizes coverSizes,
			GuideRef guide,
			int bookingsCount,
			Instant publishedAt) {
	}
}
