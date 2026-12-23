package ma.marocsphere.modules.payments;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import ma.marocsphere.modules.payments.webhooks.StripeSignature;
import org.junit.jupiter.api.Test;

/** Stripe's webhook signature (3.12): {@code t=<seconds>,v1=<HMAC-SHA256 of "t.payload">}. */
class StripeSignatureTests {

	static final String SECRET = "whsec_test_secret";

	static final String PAYLOAD = "{\"id\":\"evt_1\",\"type\":\"payment_intent.canceled\"}";

	static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

	@Test
	void aFreshSignatureWithTheSecretIsValid() {
		String header = StripeSignature.header(PAYLOAD, SECRET, NOW.getEpochSecond());
		assertThat(header).startsWith("t=" + NOW.getEpochSecond() + ",v1=");
		assertThat(StripeSignature.isValid(PAYLOAD, header, SECRET, NOW)).isTrue();
		assertThat(StripeSignature.isValid(PAYLOAD, header, SECRET, NOW.plusSeconds(299))).isTrue();
	}

	@Test
	void anotherSecretAChangedBodyOrAnOldSignatureIsRefused() {
		String header = StripeSignature.header(PAYLOAD, SECRET, NOW.getEpochSecond());
		assertThat(StripeSignature.isValid(PAYLOAD, header, "whsec_other", NOW)).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD.replace("evt_1", "evt_2"), header, SECRET, NOW)).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD, header, SECRET, NOW.plusSeconds(301))).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD, header, SECRET, NOW.minusSeconds(301))).isFalse();
	}

	@Test
	void anyOfSeveralSignaturesMayMatchAndAMalformedHeaderIsRefused() {
		String good = StripeSignature.header(PAYLOAD, SECRET, NOW.getEpochSecond());
		String v1 = good.substring(good.indexOf("v1=") + 3);
		String rolled = "t=" + NOW.getEpochSecond() + ",v1=" + "0".repeat(64) + ",v1=" + v1 + ",v0=abc";
		assertThat(StripeSignature.isValid(PAYLOAD, rolled, SECRET, NOW)).isTrue();
		assertThat(StripeSignature.isValid(PAYLOAD, null, SECRET, NOW)).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD, "", SECRET, NOW)).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD, "t=abc,v1=" + v1, SECRET, NOW)).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD, "v1=" + v1, SECRET, NOW)).isFalse();
		assertThat(StripeSignature.isValid(PAYLOAD, good, null, NOW)).isFalse();
	}
}
