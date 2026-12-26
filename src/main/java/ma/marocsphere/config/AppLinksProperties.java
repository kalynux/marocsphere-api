package ma.marocsphere.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where the three apps live, for the links in the mails (launch plan P1.1): the public site
 * ({@code SITE_URL}), the partner space ({@code PARTNER_URL}) and the staff space
 * ({@code ADMIN_URL}). Without a slash at the end.
 */
@Validated
@ConfigurationProperties("marocsphere.links")
public record AppLinksProperties(
		@NotNull(message = "SITE_URL must be set") @Pattern(regexp = ORIGIN,
				message = "SITE_URL must be an address such as https://www.example.com, without a slash at the end") String site,
		@NotNull(message = "PARTNER_URL must be set") @Pattern(regexp = ORIGIN,
				message = "PARTNER_URL must be an address such as https://partner.example.com, without a slash at the end") String partner,
		@NotNull(message = "ADMIN_URL must be set") @Pattern(regexp = ORIGIN,
				message = "ADMIN_URL must be an address such as https://admin.example.com, without a slash at the end") String admin) {

	static final String ORIGIN = "^https?://[^/\\s\"'<>]+$";

	public boolean isHttps() {
		return site.startsWith("https://") && partner.startsWith("https://") && admin.startsWith("https://");
	}
}
