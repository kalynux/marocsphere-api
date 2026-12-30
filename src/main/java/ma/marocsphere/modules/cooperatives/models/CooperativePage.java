package ma.marocsphere.modules.cooperatives.models;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import ma.marocsphere.modules.artisans.models.Craft;

/**
 * What a cooperative's page on the site says (D-211), written by staff. Embedded in {@link Cooperative}; null until
 * someone writes it.
 *
 * @param memberCount what the cooperative declares, its members without an account here included
 */
public record CooperativePage(Texts story, List<Craft> crafts, Integer foundedYear, Integer memberCount, Contact contact,
		Point location) {

	/** The same words in the three languages of the site. */
	public record Texts(String fr, String en, String ar) {
	}

	/** Each may be null. Everyone reads them: the cooperative's own, never a person's. */
	public record Contact(String phone, String email, String website) {
	}

	public record Point(double latitude, double longitude) {
	}

	public enum LicenceKind {
		/** Its number in the register of cooperatives. */
		REGISTRATION,
		LICENCE, LABEL
	}

	/**
	 * A paper the cooperative says it has. Never edited: a new number is a new licence, so that "verified" always speaks
	 * of what staff read. {@code verifiedAt} null: declared only.
	 */
	public record Licence(String id, LicenceKind kind, String name, String number, String issuer, LocalDate expiresOn,
			Instant verifiedAt, String verifiedByUserId) {

		public LicenceState state(LocalDate today) {
			if (expiresOn != null && expiresOn.isBefore(today)) {
				return LicenceState.EXPIRED;
			}
			return verifiedAt == null ? LicenceState.DECLARED : LicenceState.VERIFIED;
		}
	}

	public enum LicenceState {
		DECLARED, VERIFIED, EXPIRED
	}
}
