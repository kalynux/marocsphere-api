package ma.marocsphere.modules.guides.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.common.FilterChoice;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.models.PrivateTour;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.AccountSummary;
import ma.marocsphere.modules.users.dto.NewAccountFields;
import ma.marocsphere.modules.users.models.User;

/** Requests and responses of the guide endpoints. */
public final class GuideDtos {

	private GuideDtos() {
	}

	/**
	 * A guide's profile as it is edited: by the guide ({@code PUT /api/guide/me}) or as the
	 * {@code profile} part of the admin create / edit. A PUT replaces every field.
	 * {@code available: true} needs a certified guide. Changing the licence number of a certified
	 * guide sends them back to PENDING (an admin checks the new one).
	 */
	public record Profile(
			@Size(max = 2000, message = "Bio is at most 2000 characters") String bio,
			@Size(max = 80, message = "City is too long") String city,
			@Size(max = 10, message = "At most 10 languages")
			List<@Pattern(regexp = AccountFields.LANGUAGE, message = "Language must be a tag like fr, en or ar") String> languages,
			@Size(max = 10, message = "At most 10 specialties")
			List<@Size(min = 1, max = 60, message = "A specialty is 1 to 60 characters") String> specialties,
			@Min(value = 0, message = "Years of experience cannot be negative")
			@Max(value = 80, message = "Years of experience is at most 80") Integer yearsOfExperience,
			@Size(max = 60, message = "Licence number is too long") String licenseNumber,
			Boolean available) {
	}

	/** {@code POST /api/admin/guides} (inventory #80). */
	public record Create(
			@NotNull(message = "account is required") @Valid NewAccountFields account,
			@NotNull(message = "profile is required") @Valid Profile profile,
			CertificationStatus certificationStatus,
			@DecimalMin(value = "0", message = "Score is 0 to 5") @DecimalMax(value = "5", message = "Score is 0 to 5") Double certificationScore,
			String dmcId) {
	}

	/** {@code PUT /api/admin/guides/{id}} (inventory #81, admin part). */
	public record Update(
			@NotNull(message = "account is required") @Valid AccountFields account,
			@NotNull(message = "profile is required") @Valid Profile profile,
			@NotNull(message = "certificationStatus is required") CertificationStatus certificationStatus,
			@DecimalMin(value = "0", message = "Score is 0 to 5") @DecimalMax(value = "5", message = "Score is 0 to 5") Double certificationScore,
			String dmcId) {
	}

	/**
	 * {@code PUT /api/guide/private-tour} (ADR-002 D-1). The price is per hour, in centimes of MAD
	 * (25000 = 250.00 MAD, ADR-001 D-1). Bookable times come from the availability (3.5).
	 */
	public record PrivateTourRequest(
			@NotNull(message = "enabled is required") Boolean enabled,
			@Min(value = 100, message = "Price per hour is at least 100 (1.00 MAD)")
			@Max(value = 10_000_000, message = "Price per hour is too high") Long pricePerHour,
			@NotNull(message = "minHours is required") @Min(value = 1, message = "minHours is 1 to 12")
			@Max(value = 12, message = "minHours is 1 to 12") Integer minHours,
			@NotNull(message = "maxHours is required") @Min(value = 1, message = "maxHours is 1 to 12")
			@Max(value = 12, message = "maxHours is 1 to 12") Integer maxHours,
			@NotNull(message = "minNoticeHours is required") @Min(value = 0, message = "minNoticeHours is 0 to 168")
			@Max(value = 168, message = "minNoticeHours is 0 to 168") Integer minNoticeHours) {
	}

	/** A guide as they see themselves and as the admins see them. */
	public record GuideResponse(
			String id,
			AccountSummary account,
			String bio,
			String city,
			List<String> languages,
			List<String> specialties,
			Integer yearsOfExperience,
			String licenseNumber,
			CertificationStatus certificationStatus,
			Double certificationScore,
			boolean available,
			boolean listed,
			String dmcId,
			PrivateTour privateTour,
			VisitPoint visitPoint,
			double ratingAverage,
			int ratingCount,
			Instant createdAt) {

		public static GuideResponse of(Guide g, User user) {
			return new GuideResponse(g.getId(), AccountSummary.of(user), g.getBio(), g.getCity(), g.getLanguages(),
					g.getSpecialties(), g.getYearsOfExperience(), g.getLicenseNumber(), g.getCertificationStatus(),
					g.getCertificationScore(), g.isAvailable(), g.isListed(), g.getDmcId(), g.getPrivateTour(),
					g.getVisitPoint(), g.getRatingAverage(), g.getRatingCount(), g.getCreatedAt());
		}
	}

	/** The private tour as the public sees it: only when it is on. */
	public record PublicPrivateTour(long pricePerHour, String currency, int minHours, int maxHours, int minNoticeHours) {

		static PublicPrivateTour of(PrivateTour t) {
			return t == null || !t.enabled() || t.pricePerHour() == null ? null
					: new PublicPrivateTour(t.pricePerHour(), t.currency(), t.minHours(), t.maxHours(), t.minNoticeHours());
		}
	}

	/** What the public list of guides can be filtered by (P2.8, D-88). */
	public record Filters(List<FilterChoice> cities, List<FilterChoice> languages) {
	}

	/** A guide as the marketplace shows them: certified, never an email, phone or licence number, nor a point they do not show. */
	public record PublicGuideResponse(
			String id,
			String firstName,
			String lastName,
			String bio,
			String city,
			List<String> languages,
			List<String> specialties,
			Integer yearsOfExperience,
			PublicPrivateTour privateTour,
			VisitPoint.Public visitPoint,
			double ratingAverage,
			int ratingCount) {

		public static PublicGuideResponse of(Guide g, User user) {
			return new PublicGuideResponse(g.getId(), user == null ? null : user.getFirstName(),
					user == null ? null : user.getLastName(), g.getBio(), g.getCity(), g.getLanguages(),
					g.getSpecialties(), g.getYearsOfExperience(), PublicPrivateTour.of(g.getPrivateTour()),
					VisitPoint.shown(g.getVisitPoint()),
					g.getRatingAverage(), g.getRatingCount());
		}
	}
}
