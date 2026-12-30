package ma.marocsphere.modules.passports.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.passports.models.PassportFact;

/** The passports of the objects (D-215). */
public final class PassportDtos {

	private PassportDtos() {
	}

	/** A page of the site; {@code onSite} false when it cannot be opened now. */
	public record Link(String id, String name, boolean onSite) {
	}

	/** {@code verifiedOn}: null when only the artisan says it. */
	public record Fact(PassportFact.Kind kind, String value, LocalDate declaredOn, LocalDate verifiedOn) {
	}

	/** What the QR code opens. {@code cooperative}: null when the artisan is in none. */
	public record PublicPassport(int number, String name, boolean uniquePiece, String coverUrl, ImageView.Sizes coverSizes,
			List<Fact> facts, String words, Link artisan, Link cooperative, Link product, Instant updatedAt) {
	}

	public record PublicRef(int number, String name) {
	}

	public record StaffPassport(String id, int number, String name, boolean uniquePiece, List<PassportFact> facts, String words,
			LocalDate nameAgreedOn, Link artisan, Link cooperative, Link product, boolean complete, Instant publishedAt,
			Instant createdAt, Instant updatedAt) {
	}

	public record FactRequest(@NotNull PassportFact.Kind kind, @NotBlank @Size(max = 200) String value,
			@NotNull LocalDate declaredOn, LocalDate verifiedOn) {
	}

	/** A fact the artisan does not know is left out. */
	public record PassportRequest(@NotBlank @Size(max = 80) String name, boolean uniquePiece,
			@NotNull @Size(max = 5) List<@NotNull @Valid FactRequest> facts, @Size(max = 500) String words,
			LocalDate nameAgreedOn) {
	}

	public record CreateRequest(@NotBlank String productId, @NotNull @Valid PassportRequest passport) {
	}
}
