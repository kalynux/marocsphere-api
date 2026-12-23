package ma.marocsphere.modules.payments.providers;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

import ma.marocsphere.modules.payments.models.Payment;
import org.bson.types.ObjectId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * {@code PAYMENT_PROVIDER=fake} (D-49): takes no money and never calls anyone. Ids look like
 * Stripe's ({@code fake_pi_…}, {@code fake_re_…}) so logs read the same. The client "pays" with
 * {@code POST /api/public/fake-payments/confirm}, which answers what {@code FAKE_PAYMENT_RESULT}
 * says. {@code ProductionSafetyCheck} refuses it in production.
 */
@Component
@ConditionalOnProperty(name = "marocsphere.payments.provider", havingValue = "fake")
public class FakePaymentProvider implements PaymentProvider {

	/** How long the fake "bank" holds a card: Stripe's usual 7 days for an online card payment. */
	public static final long HOLD_DAYS = 7;

	private static final SecureRandom RANDOM = new SecureRandom();

	private final Clock clock;

	public FakePaymentProvider(Clock clock) {
		this.clock = clock;
	}

	@Override
	public String name() {
		return "fake";
	}

	@Override
	public Intent createIntent(IntentRequest request) {
		String id = "fake_pi_" + new ObjectId().toHexString();
		byte[] secret = new byte[16];
		RANDOM.nextBytes(secret);
		return new Intent(id, id + "_secret_" + HexFormat.of().formatHex(secret));
	}

	@Override
	public Captured capture(String intentId, long amount) {
		// Nothing is held, so nothing to charge, and no fee to report.
		return new Captured(null);
	}

	@Override
	public void cancel(String intentId) {
		// Nothing is held, so nothing to release.
	}

	@Override
	public String refund(String intentId, long amount, String idempotencyKey) {
		return "fake_re_" + new ObjectId().toHexString();
	}

	@Override
	public Payment.Fee fee(String intentId) {
		return null;
	}

	@Override
	public Instant captureBefore(String intentId) {
		return clock.instant().plus(Duration.ofDays(HOLD_DAYS));
	}
}
