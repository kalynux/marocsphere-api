package ma.marocsphere.modules.payments.controllers;

import java.time.Clock;
import java.time.Duration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.providers.FakePaymentProvider;
import ma.marocsphere.modules.payments.services.PaymentService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The fake's "card form" (D-49): the client's browser sends the {@code clientSecret} it received
 * with the booking, as it will send it to Stripe. Exists only with {@code PAYMENT_PROVIDER=fake}.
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
	private final Clock clock;

	public FakePaymentController(PaymentService payments, PaymentProperties properties, Clock clock) {
		this.payments = payments;
		this.properties = properties;
		this.clock = clock;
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
		String intent = payment.getProviderIntentId();
		Payment after = switch (result) {
			case SUCCEEDED -> payments.authorized(intent, clock.instant().plus(Duration.ofDays(FakePaymentProvider.HOLD_DAYS)));
			case FAILED -> payments.failed(intent, PaymentStatus.FAILED, "The card was declined (fake)");
			case CANCELED -> payments.failed(intent, PaymentStatus.CANCELLED, "The payment was cancelled (fake)");
			case REQUIRES_ACTION -> payment;
		};
		return ApiResponse.ok(new ConfirmResponse(after.getId(), result.name(), after.getStatus()));
	}
}
