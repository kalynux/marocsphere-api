package ma.marocsphere.modules.whatsapp.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.whatsapp.services.WhatsAppService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/webhooks/whatsapp} (D-217): what WAHA tells, believed only when signed with
 * {@code WHATSAPP_WEBHOOK_SECRET}. Exists only with {@code WHATSAPP_ENABLED=true}.
 */
@RestController
@ConditionalOnProperty(name = "marocsphere.whatsapp.enabled", havingValue = "true")
public class WhatsAppWebhookController {

	private final WhatsAppService whatsapp;

	public WhatsAppWebhookController(WhatsAppService whatsapp) {
		this.whatsapp = whatsapp;
	}

	@PostMapping(path = "/api/webhooks/whatsapp", consumes = "application/json")
	public ApiResponse<Void> receive(@RequestBody String payload,
			@RequestHeader(name = "X-Webhook-Hmac", required = false) String signature) {
		whatsapp.receive(payload, signature);
		return ApiResponse.ok(null);
	}
}
