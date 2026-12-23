package ma.marocsphere.modules.payments.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.payments.webhooks.StripeEventHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * The fake's "card form" (D-49): the client's browser sends the {@code clientSecret} it received
 * with the booking, as it will send it to Stripe. Exists only with {@code PAYMENT_PROVIDER=fake}.
 *
 * <p>The outcome is turned into the event Stripe would send to the webhook and handed to the same
 * {@link StripeEventHandler} (3.12, D-67), so the fake exercises the real code path.
 *
 * <p>{@code result} picks the outcome for this one call (to try a declined card in a demo);
 * left out, {@code FAKE_PAYMENT_RESULT} decides. Public, like Stripe's own confirm: the secret is
 * the proof.
 */
@RestController
@RequestMapping("/api/public/fake-payments")
@ConditionalOnProperty(name = "marocsphere.payments.provider", havingValue = "fake")
public class FakePaymentController {

	private final PaymentService payments;
	private final PaymentProperties properties;
	private final StripeEventHandler events;

	public FakePaymentController(PaymentService payments, PaymentProperties properties, StripeEventHandler events) {
		this.payments = payments;
		this.properties = properties;
		this.events = events;
	}

	public record ConfirmRequest(@NotBlank(message = "clientSecret is required") String clientSecret,
			PaymentProperties.FakeResult result) {
	}

	public record ConfirmResponse(String paymentId, String result, PaymentStatus status) {
	}

	@PostMapping("/confirm")
	public ApiResponse<ConfirmResponse> confirm(@Valid @RequestBody ConfirmRequest body) {
		Payment payment = payments.findByClientSecret(body.clientSecret())
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Payment not found"));
		if (payment.getStatus() != PaymentStatus.REQUIRES_PAYMENT) {
			throw new AppException(ErrorCode.PAYMENT_NOT_PAYABLE);
		}
		PaymentProperties.FakeResult result = body.result() == null ? properties.fakeResult() : body.result();
		ObjectNode event = switch (result) {
			case SUCCEEDED -> event("MANUAL".equals(payment.getCaptureMethod())
					? "payment_intent.amount_capturable_updated" : "payment_intent.succeeded", payment);
			case FAILED -> {
				ObjectNode e = event("payment_intent.payment_failed", payment);
				intent(e).putObject("last_payment_error").put("message", "The card was declined (fake)");
				yield e;
			}
			case CANCELED -> {
				ObjectNode e = event("payment_intent.canceled", payment);
				intent(e).put("cancellation_reason", "fake");
				yield e;
			}
			case REQUIRES_ACTION -> null;
		};
		if (event != null) {
			events.handle(event);
		}
		Payment after = payments.require(payment.getId());
		return ApiResponse.ok(new ConfirmResponse(after.getId(), result.name(), after.getStatus()));
	}

	private static ObjectNode event(String type, Payment payment) {
		ObjectNode event = JsonNodeFactory.instance.objectNode();
		event.put("id", "evt_fake_" + payment.getId());
		event.put("type", type);
		ObjectNode intent = event.putObject("data").putObject("object");
		intent.put("id", payment.getProviderIntentId());
		intent.put("amount", payment.getAmount());
		return event;
	}

	private static ObjectNode intent(ObjectNode event) {
		return (ObjectNode) event.get("data").get("object");
	}
}
