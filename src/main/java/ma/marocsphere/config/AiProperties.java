package ma.marocsphere.config;

import java.time.Duration;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The AI services (3.9, D-62): the client assistant and the admin price predictions, both n8n
 * workflows the API calls by webhook (contract in {@code docs/n8n/N8N-CONTRACT.md}).
 *
 * <ul>
 *   <li>{@code AI_PROVIDER=fake}: canned answers, nothing called. For a laptop and the tests,
 *       until the workflows exist. Refused in production ({@link ProductionSafetyCheck}).</li>
 *   <li>{@code AI_PROVIDER=n8n}: POSTs to {@code AI_ASSISTANT_WEBHOOK_URL} and
 *       {@code AI_PRICING_WEBHOOK_URL}, with {@code AI_WEBHOOK_SECRET} in the
 *       {@code X-Webhook-Secret} header (n8n's Header Auth checks it).</li>
 *   <li>{@code AI_PROVIDER=none}: both are off (launch plan P1.14, D-77). Their routes answer
 *       {@code 503 ASSISTANT_DISABLED} / {@code PRICING_DISABLED}, and the apps hide them. Allowed in production.</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("marocsphere.ai")
public record AiProperties(
		@NotNull(message = "AI_PROVIDER must be fake, n8n or none") Provider provider,
		String assistantWebhookUrl,
		String pricingWebhookUrl,
		String webhookSecret,
		String healthUrl,
		@NotNull(message = "AI_CONNECT_TIMEOUT must be a duration such as 5s") Duration connectTimeout,
		@NotNull(message = "AI_ASSISTANT_TIMEOUT must be a duration such as 60s") Duration assistantTimeout,
		@NotNull(message = "AI_PRICING_TIMEOUT must be a duration such as 30s") Duration pricingTimeout) {

	/** The secret is long enough not to be guessed. */
	public static final int MIN_SECRET_LENGTH = 32;

	public enum Provider {
		FAKE, N8N, NONE
	}

	@AssertTrue(message = "AI_PROVIDER=n8n needs AI_ASSISTANT_WEBHOOK_URL and AI_PRICING_WEBHOOK_URL (http:// or https://)")
	public boolean isN8nUrlsComplete() {
		return provider != Provider.N8N || (http(assistantWebhookUrl) && http(pricingWebhookUrl));
	}

	@AssertTrue(message = "AI_PROVIDER=n8n needs AI_WEBHOOK_SECRET, at least 32 characters")
	public boolean isN8nSecretComplete() {
		return provider != Provider.N8N || (webhookSecret != null && webhookSecret.length() >= MIN_SECRET_LENGTH);
	}

	@AssertTrue(message = "AI_HEALTH_URL must start with http:// or https://, or be left out")
	public boolean isHealthUrlHttp() {
		return provider != Provider.N8N || !hasHealthUrl() || http(healthUrl);
	}

	/** Neither the assistant nor the price predictions exist on this deployment. */
	public boolean isOff() {
		return provider == Provider.NONE;
	}

	public boolean hasHealthUrl() {
		return healthUrl != null && !healthUrl.isBlank();
	}

	private static boolean http(String url) {
		return url != null && (url.startsWith("http://") || url.startsWith("https://"));
	}
}
