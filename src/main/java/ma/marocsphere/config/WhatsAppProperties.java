package ma.marocsphere.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The assistant on WhatsApp, through a WAHA server of its own (D-217). It answers who writes first and never starts a
 * conversation.
 *
 * @param enabled {@code WHATSAPP_ENABLED} (false). Off, the webhook does not exist
 * @param url {@code WHATSAPP_URL}: the WAHA server, on the private network
 * @param apiKey {@code WHATSAPP_API_KEY}: the key WAHA asks for
 * @param session {@code WHATSAPP_SESSION} (default): the only session whose messages are read
 * @param webhookSecret {@code WHATSAPP_WEBHOOK_SECRET}: WAHA signs each call with it
 */
@Validated
@ConfigurationProperties("marocsphere.whatsapp")
public record WhatsAppProperties(@NotNull(message = "WHATSAPP_ENABLED must be true or false") Boolean enabled,
		String url, String apiKey, String session, String webhookSecret) {

	@AssertTrue(message = "WHATSAPP_ENABLED=true needs WHATSAPP_URL (http:// or https://, without a slash at the end), WHATSAPP_API_KEY and WHATSAPP_SESSION")
	public boolean isServerComplete() {
		return !Boolean.TRUE.equals(enabled) || (url != null && url.matches("https?://[^\\s]*[^/\\s]") && filled(apiKey) && filled(session));
	}

	@AssertTrue(message = "WHATSAPP_ENABLED=true needs WHATSAPP_WEBHOOK_SECRET, at least 32 characters")
	public boolean isSecretComplete() {
		return !Boolean.TRUE.equals(enabled)
				|| (webhookSecret != null && webhookSecret.length() >= AiProperties.MIN_SECRET_LENGTH);
	}

	private static boolean filled(String s) {
		return s != null && !s.isBlank();
	}
}
