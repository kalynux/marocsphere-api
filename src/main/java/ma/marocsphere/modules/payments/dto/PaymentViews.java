package ma.marocsphere.modules.payments.dto;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;

/** A payment as the back office sees it (3.12). Never the client secret. */
public final class PaymentViews {

	private PaymentViews() {
	}

	public record AdminPayment(String id, Payment.Purpose purpose, String purposeId, String clientId, String provider,
			String providerIntentId, long amount, String currency, String captureMethod, PaymentStatus status,
			Instant captureBefore, long amountCaptured, Instant capturedAt, long amountRefunded, long refundable,
			List<Payment.Refund> refunds, String failureReason, Payment.Fee fee, Instant createdAt, Instant updatedAt) {

		public static AdminPayment of(Payment p) {
			return new AdminPayment(p.getId(), p.getPurpose(), p.getPurposeId(), p.getClientId(), p.getProvider(),
					p.getProviderIntentId(), p.getAmount(), p.getCurrency(), p.getCaptureMethod(), p.getStatus(),
					p.getCaptureBefore(), p.getAmountCaptured(), p.getCapturedAt(), p.getAmountRefunded(), p.refundable(), p.getRefunds(),
					p.getFailureReason(), p.getFee(), p.getCreatedAt(), p.getUpdatedAt());
		}
	}
}
