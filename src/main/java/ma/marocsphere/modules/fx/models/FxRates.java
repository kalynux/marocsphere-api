package ma.marocsphere.modules.fx.models;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * The latest rates from MAD (3.13, ADR-002 D-9): one document, {@value #ID}. For showing
 * approximate prices only; every charge is in MAD (D-39). {@code rates}: how much of each
 * currency one MAD buys. {@code providerUpdatedAt}: when the source last changed them.
 */
@Document(Collections.FX_RATES)
public record FxRates(@Id String id, String base, Map<String, BigDecimal> rates, String source,
		Instant providerUpdatedAt, Instant fetchedAt) {

	public static final String ID = "current";
}
