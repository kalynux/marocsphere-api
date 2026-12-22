package ma.marocsphere.config;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code PLATFORM_COMMISSION_PERCENT}: the share of each sale the platform keeps, in PERCENT
 * ({@code 5} means 5 %, not 0.05). The platform collects every payment and pays artisans and
 * guides the rest (D-31). Required, with no default: a missing value must stop the app rather
 * than silently charge 0 %.
 *
 * <p>Read by the payments module (3.12) when it computes what each artisan or guide is owed.
 * Each order or booking must record the rate it was charged at, so changing this variable later
 * never rewrites what past sales owe.
 */
@Validated
@ConfigurationProperties("marocsphere.commerce")
public record CommerceProperties(
		@NotNull(message = "PLATFORM_COMMISSION_PERCENT must be set")
		@DecimalMin(value = "0", message = "PLATFORM_COMMISSION_PERCENT must be between 0 and 100")
		@DecimalMax(value = "100", message = "PLATFORM_COMMISSION_PERCENT must be between 0 and 100")
		BigDecimal commissionPercent) {
}
