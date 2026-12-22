package ma.marocsphere.modules.experiences.dto;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;

/** What the experience endpoints answer. Built by {@code ExperienceViewer}. */
public final class ExperienceViews {

	private ExperienceViews() {
	}

	/**
	 * The guide's own experience, drafts included. {@code publishProblems} is empty when it can
	 * be published; {@code onMarketplace} says whether visitors see it now (published and the
	 * guide listed: certified, available, account enabled).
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
			List<ImageView> images,
			String coverUrl,
			double ratingAverage,
			int ratingCount,
			int bookingsCount,
			Instant createdAt,
			Instant updatedAt) {
	}

	public record GuideRef(String id, String firstName, String lastName, String city, double ratingAverage,
			int ratingCount) {
	}

	/** A card in a marketplace list. */
	public record ExperienceCard(
			String id,
			String title,
			ExperienceCategory category,
			String city,
			String coverUrl,
			long pricePerPerson,
			String currency,
			int durationMinutes,
			int maxParticipants,
			List<String> languages,
			GuideRef guide,
			double ratingAverage,
			int ratingCount,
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
			GuideRef guide,
			double ratingAverage,
			int ratingCount,
			int bookingsCount,
			Instant publishedAt) {
	}
}
