package ma.marocsphere.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The partners around a departure (D-216).
 *
 * @param commissionsAllowed {@code NETWORK_COMMISSIONS_ALLOWED} (false): a part of the price for who proposes a departure
 * and for MarocSphere. Law 11-16 may ask a licence for it: it stays off until the ministry has answered in writing
 */
@Validated
@ConfigurationProperties("marocsphere.network")
public record NetworkProperties(
		@NotNull(message = "NETWORK_COMMISSIONS_ALLOWED must be true or false") Boolean commissionsAllowed) {
}
