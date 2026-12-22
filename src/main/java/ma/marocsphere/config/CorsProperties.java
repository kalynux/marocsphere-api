package ma.marocsphere.config;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code CORS_ALLOWED_ORIGINS}: comma-separated list of the frontends allowed to call the API
 * from a browser, e.g. {@code http://localhost:4200,https://marocsphere.com}.
 */
@Validated
@ConfigurationProperties("marocsphere.cors")
public record CorsProperties(@NotEmpty(message = "CORS_ALLOWED_ORIGINS must be set") List<String> allowedOrigins) {
}
