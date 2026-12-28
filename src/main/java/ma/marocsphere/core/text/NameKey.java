package ma.marocsphere.core.text;

import java.text.Normalizer;
import java.util.Locale;

/**
 * The comparison key of a human-typed name: lowercase, accents removed, everything but letters
 * and digits removed. {@code "Coopérative  Tissage-Aït"} and {@code "cooperative tissage ait"}
 * get the same key, {@code cooperativetissageait}.
 *
 * <p>Used for {@code cooperatives.nameKey} (ADR-001 § 5): search, and the unique index that stops
 * an artisan from creating a duplicate at sign-up (D-37).
 */
public final class NameKey {

	private NameKey() {
	}

	/** The key stored beside a text that may be missing: no text, no key. */
	public static String ofNullable(String name) {
		return name == null ? null : of(name);
	}

	public static String of(String name) {
		if (name == null) {
			return "";
		}
		String decomposed = Normalizer.normalize(name, Normalizer.Form.NFD);
		return decomposed.replaceAll("\\p{M}", "")
			.toLowerCase(Locale.ROOT)
			.replaceAll("[^\\p{L}\\p{N}]", "");
	}
}
