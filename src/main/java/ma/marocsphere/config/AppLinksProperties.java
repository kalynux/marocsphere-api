package ma.marocsphere.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import ma.marocsphere.core.auth.Role;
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

	/** The app a person signs in to (D-36). */
	public String appOf(Role role) {
		if (role.isStaff()) {
			return admin;
		}
		return role == Role.ARTISAN || role == Role.GUIDE ? partner : site;
	}

	public boolean isHttps() {
		return site.startsWith("https://") && partner.startsWith("https://") && admin.startsWith("https://");
	}
}
