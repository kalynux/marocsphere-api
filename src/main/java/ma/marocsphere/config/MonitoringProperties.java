package ma.marocsphere.config;

import java.net.URI;

import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where errors and the sign of life go (launch plan P1.13, D-85). Both may be left out on a laptop: nothing
 * is sent then. Production refuses to start without the first.
 *
 * @param errorsDsn {@code ERROR_TRACKING_DSN}: the address of our project in GlitchTip, its key included
 * ({@code http://<key>@<host>/<project number>})
 * @param heartbeatUrl {@code MONITORING_HEARTBEAT_URL}: the address Better Stack expects a call on
 */
@Validated
@ConfigurationProperties("marocsphere.monitoring")
public record MonitoringProperties(
		@Pattern(regexp = "|https?://[^@/\\s]+@[^@/\\s]+/\\d+",
				message = "ERROR_TRACKING_DSN must look like http://key@host/1, or be left out") String errorsDsn,
		@Pattern(regexp = "|https?://\\S+",
				message = "MONITORING_HEARTBEAT_URL must be an http(s) address, or be left out") String heartbeatUrl) {

	public boolean tracksErrors() {
		return errorsDsn != null && !errorsDsn.isBlank();
	}

	public boolean hasHeartbeat() {
		return heartbeatUrl != null && !heartbeatUrl.isBlank();
	}

	/** The address GlitchTip answers on when it and its database work. */
	public URI errorsHealth() {
		URI dsn = URI.create(errorsDsn);
		String port = dsn.getPort() < 0 ? "" : ":" + dsn.getPort();
		return URI.create(dsn.getScheme() + "://" + dsn.getHost() + port + "/_health/full/");
	}
}
