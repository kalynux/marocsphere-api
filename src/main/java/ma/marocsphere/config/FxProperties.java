package ma.marocsphere.config;

import java.time.Duration;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Approximate EUR / USD prices for foreign visitors, display only (D-39, ADR-002 D-9, 3.13).
 *
 * <ul>
 *   <li>{@code FX_PROVIDER=none}: no rates; {@code GET /api/public/fx-rates} answers {@code null}
 *       and the pages show MAD only;</li>
 *   <li>{@code fake}: fixed rates, for development; refused in production;</li>
 *   <li>{@code url}: a JSON feed at {@code FX_RATES_URL} with {@code rates.EUR} and
 *       {@code rates.USD} against MAD (ExchangeRate-API's open endpoint has this shape:
 *       {@code https://open.er-api.com/v6/latest/MAD}; its pages must credit it).</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("marocsphere.fx")
public record FxProperties(
		@NotNull(message = "FX_PROVIDER must be none, fake or url") Provider provider,
		String ratesUrl,
		@NotNull(message = "FX_TIMEOUT must be set") Duration timeout) {

	public enum Provider {
		NONE, FAKE, URL
	}

	@AssertTrue(message = "FX_PROVIDER=url needs FX_RATES_URL (https://…)")
	public boolean isUrlComplete() {
		return provider != Provider.URL || (ratesUrl != null && ratesUrl.startsWith("http"));
	}
}
