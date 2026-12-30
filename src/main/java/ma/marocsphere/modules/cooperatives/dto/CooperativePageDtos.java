package ma.marocsphere.modules.cooperatives.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.cooperatives.models.CooperativePage;

/** The cooperatives' pages (D-211). */
public final class CooperativePageDtos {

	private CooperativePageDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	public record StoryRequest(
			@NotBlank(message = "The story in French is required") @Size(max = 2000, message = "At most 2000 characters") String fr,
			@NotBlank(message = "The story in English is required") @Size(max = 2000, message = "At most 2000 characters") String en,
			@NotBlank(message = "The story in Arabic is required") @Size(max = 2000, message = "At most 2000 characters") String ar) {
	}

	/** Inside a box around the country, as for a partner's visit point: it catches swapped coordinates. */
	public record PointRequest(
			@NotNull(message = "latitude is required") @DecimalMin(value = "20.5", message = "The point must be in Morocco")
			@DecimalMax(value = "36.1", message = "The point must be in Morocco") Double latitude,
			@NotNull(message = "longitude is required") @DecimalMin(value = "-17.3", message = "The point must be in Morocco")
			@DecimalMax(value = "-0.9", message = "The point must be in Morocco") Double longitude) {
	}

	/** Replaces the whole page: what is left out is cleared. */
	public record PageRequest(
			@Valid StoryRequest story,
			@Size(max = 14, message = "At most 14 crafts") List<@NotNull(message = "A craft is empty") Craft> crafts,
			@Min(value = 1900, message = "foundedYear is 1900 or later") @Max(value = 2100, message = "foundedYear is not a year") Integer foundedYear,
			@Min(value = 1, message = "memberCount is at least 1") @Max(value = 100_000, message = "memberCount is too large") Integer memberCount,
			@Pattern(regexp = "\\s*|\\+?[0-9 ().-]{6,30}", message = "phone is not a phone number") String phone,
			@Email(message = "email is not valid") @Size(max = 254, message = "email is too long") String email,
			@Pattern(regexp = "\\s*|https?://[^\\s\"<>]+", message = "website starts with https://") @Size(max = 300, message = "website is too long") String website,
			@Valid PointRequest location) {
	}

	public record LicenceRequest(
			@NotNull(message = "kind is required") CooperativePage.LicenceKind kind,
			@NotBlank(message = "name is required") @Size(max = 120, message = "name has at most 120 characters") String name,
			@Size(max = 80, message = "number has at most 80 characters") String number,
			@Size(max = 120, message = "issuer has at most 120 characters") String issuer,
			LocalDate expiresOn) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/** {@code verifiedOn}: when staff read the paper; null while it is only declared. */
	public record LicenceView(CooperativePage.LicenceKind kind, String name, String number, String issuer,
			LocalDate expiresOn, CooperativePage.LicenceState state, Instant verifiedOn) {
	}

	/** {@code artisanCount}: its artisans on the site. {@code verified}: staff read a paper that is still valid. */
	public record Card(String id, String name, String city, CooperativePage.Texts story, List<Craft> crafts,
			ImageView.Sizes cover, CooperativePage.Point location, long artisanCount, boolean verified) {
	}

	/** {@code memberCount} is what the cooperative declares. */
	public record Page(String id, String name, String city, CooperativePage.Texts story, List<Craft> crafts,
			ImageView.Sizes cover, CooperativePage.Point location, long artisanCount, boolean verified, Integer foundedYear,
			Integer memberCount, CooperativePage.Contact contact, List<LicenceView> licences) {
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	public record StaffLicence(String id, CooperativePage.LicenceKind kind, String name, String number, String issuer,
			LocalDate expiresOn, CooperativePage.LicenceState state, Instant verifiedAt, String verifiedByUserId) {
	}

	/** {@code missing}: what it needs before it can be published, {@code city} and {@code story}. */
	public record StaffPage(String id, String name, String city, String createdByUserId, long artisanCount, Instant createdAt,
			CooperativePage page, ImageView.Sizes cover, List<StaffLicence> licences, Instant publishedAt,
			List<String> missing) {
	}
}
