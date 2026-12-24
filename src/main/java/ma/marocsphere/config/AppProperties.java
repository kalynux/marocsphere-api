package ma.marocsphere.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code APP_ENV}: which environment this process runs in. The migration ledger records it,
 * because "applied" is only ever true of one database.
 *
 * <ul>
 *   <li>{@code development}, {@code test}: a laptop or CI. Anything goes.</li>
 *   <li>{@code preview}: on the internet with the stand-ins (D-73): hosted like production
 *       (secure cookie on the domain, images on R2, no seed) while the fake payment provider,
 *       carrier and assistant still answer. The frontends show a "test site" banner.</li>
 *   <li>{@code production}: real money, real parcels; every stand-in is refused.</li>
 * </ul>
 *
 * Any other value refuses to start: a typo such as {@code prod} would otherwise skip every check
 * that production needs.
 */
@Validated
@ConfigurationProperties("marocsphere")
public record AppProperties(
		@NotBlank(message = "APP_ENV must be set")
		@Pattern(regexp = "development|test|preview|production",
				message = "APP_ENV must be development, test, preview or production") String environment) {

	public boolean isProduction() {
		return "production".equals(environment);
	}

	/** On the internet: production or preview. A hosted database starts empty (D-33, D-73). */
	public boolean isHosted() {
		return isProduction() || "preview".equals(environment);
	}
}
