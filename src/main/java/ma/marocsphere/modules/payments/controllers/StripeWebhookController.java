package ma.marocsphere.modules.payments.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.payments.webhooks.StripeWebhookService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/webhooks/stripe} (ADR-002 D-7): open to anyone, believed only when signed with
 * {@code STRIPE_WEBHOOK_SECRET}. The body is read as it came: the signature covers those exact
 * bytes. Exists only with {@code PAYMENT_PROVIDER=stripe}.
 */
@RestController
@ConditionalOnProperty(name = "marocsphere.payments.provider", havingValue = "stripe")
public class StripeWebhookController {

	private final StripeWebhookService webhooks;

	public StripeWebhookController(StripeWebhookService webhooks) {
		this.webhooks = webhooks;
	}

	public record Received(String result) {
	}

	@PostMapping(path = "/api/webhooks/stripe", consumes = "application/json")
	public ApiResponse<Received> receive(@RequestBody String payload,
			@RequestHeader(name = "Stripe-Signature", required = false) String signature) {
		return ApiResponse.ok(new Received(webhooks.receive(payload, signature).name()));
	}
}
