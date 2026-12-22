package ma.marocsphere.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code APP_ENV}: which environment this process runs in ({@code development}, {@code test},
 * {@code production}). The migration ledger records it, because "applied" is only ever true of
 * one database.
 */
@Validated
@ConfigurationProperties("marocsphere")
public record AppProperties(@NotBlank(message = "APP_ENV must be set") String environment) {
}
