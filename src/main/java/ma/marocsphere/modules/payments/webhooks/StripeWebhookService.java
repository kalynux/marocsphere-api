package ma.marocsphere.modules.payments.webhooks;

import java.time.Clock;

import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.payments.models.WebhookEvent;
import ma.marocsphere.modules.payments.repositories.WebhookEventRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Receives Stripe's webhooks (ADR-002 D-7): the signature first, then each event once. An event
 * is stored before it is handled; if handling fails, the call fails and Stripe sends it again
 * (it retries for 3 days), and the retry handles it again.
 */
@Service
@ConditionalOnProperty(name = "marocsphere.payments.provider", havingValue = "stripe")
public class StripeWebhookService {

	/** What the call did, for the answer and the tests. */
	public enum Result {
		PROCESSED, IGNORED, DUPLICATE
	}

	private final PaymentProperties props;
	private final WebhookEventRepository events;
	private final StripeEventHandler handler;
	private final ObjectMapper json;
	private final Clock clock;

	public StripeWebhookService(PaymentProperties props, WebhookEventRepository events, StripeEventHandler handler,
			ObjectMapper json, Clock clock) {
		this.props = props;
		this.events = events;
		this.handler = handler;
		this.json = json;
		this.clock = clock;
	}

	public Result receive(String payload, String signature) {
		if (!StripeSignature.isValid(payload, signature, props.stripe().webhookSecret(), clock.instant())) {
			throw new AppException(ErrorCode.WEBHOOK_SIGNATURE_INVALID);
		}
		JsonNode event;
		try {
			event = json.readTree(payload);
		}
		catch (JacksonException ex) {
			throw new AppException(ErrorCode.REQUEST_MALFORMED, "The webhook body is not JSON");
		}
		String id = event.path("id").asString("");
		if (id.isBlank()) {
			throw new AppException(ErrorCode.REQUEST_MALFORMED, "The webhook event has no id");
		}
		WebhookEvent stored;
		try {
			stored = events.insert(new WebhookEvent(id, event.path("type").asString(""), clock.instant()));
		}
		catch (DuplicateKeyException ex) {
			stored = events.findById(id).orElseThrow();
			if (stored.getStatus() == WebhookEvent.Status.PROCESSED) {
				return Result.DUPLICATE;
			}
		}
		StripeEventHandler.Outcome outcome = handler.handle(event);
		stored.processed(outcome.name(), clock.instant());
		events.save(stored);
		return outcome == StripeEventHandler.Outcome.PROCESSED ? Result.PROCESSED : Result.IGNORED;
	}
}
