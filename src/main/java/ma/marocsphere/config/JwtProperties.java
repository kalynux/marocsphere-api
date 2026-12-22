package ma.marocsphere.config;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings, from {@code JWT_SECRET}, {@code JWT_TTL}, {@code JWT_ISSUER}.
 * {@code @Validated} makes the app refuse to start when the secret is missing or too short —
 * the fail-fast check wi-mall does at boot.
 */
@Validated
@ConfigurationProperties("marocsphere.jwt")
public record JwtProperties(
		@NotBlank(message = "JWT_SECRET must be set")
		@Size(min = 32, message = "JWT_SECRET must be at least 32 characters") String secret,
		@NotNull(message = "JWT_TTL must be set") Duration ttl,
		@NotBlank(message = "JWT_ISSUER must be set") String issuer) {

	@Override
	public String toString() {
		return "JwtProperties[secret=***, ttl=" + ttl + ", issuer=" + issuer + "]";
	}
}
