package ma.marocsphere.modules.fx.sources;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** Where the display rates come from (3.13): the fake, or a JSON feed. Throws when it cannot answer. */
public interface FxRateSource {

	/** {@code fake} or {@code url}: stored with the rates. */
	String name();

	/** EUR and USD for one MAD, and when the source last changed them. */
	Fetched fetch();

	record Fetched(Map<String, BigDecimal> rates, Instant updatedAt) {
	}
}
