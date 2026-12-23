package ma.marocsphere.modules.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.models.WebhookEvent;
import ma.marocsphere.modules.payments.webhooks.StripeSignature;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

/**
 * {@code PAYMENT_PROVIDER=stripe} against a stand-in for Stripe's API (3.12, D-67): what the API
 * sends, how the webhook moves the booking, and that a replay or a forged event changes nothing.
 */
class StripeTests extends BookingApiTest {

	static final String KEY = "sk_test_stand_in";

	static final String WEBHOOK_SECRET = "whsec_stand_in";

	static final HttpServer SERVER;

	static final AtomicInteger IDS = new AtomicInteger();

	/** {@code method path} → status and body, instead of the default answer. */
	static final Map<String, Object[]> ANSWERS = new ConcurrentHashMap<>();

	static final List<Map<String, String>> RECEIVED = java.util.Collections.synchronizedList(new ArrayList<>());

	static final long CAPTURE_BEFORE = Instant.now().plus(6, ChronoUnit.DAYS).getEpochSecond();

	static {
		try {
			SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
		SERVER.createContext("/v1/", StripeTests::answer);
		SERVER.start();
	}

	static void answer(HttpExchange ex) throws IOException {
		String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		String path = ex.getRequestURI().getPath();
		String key = ex.getRequestMethod() + " " + path;
		RECEIVED.add(Map.of("call", key, "query", String.valueOf(ex.getRequestURI().getRawQuery()), "body", body,
				"auth", String.valueOf(ex.getRequestHeaders().getFirst("Authorization")),
				"version", String.valueOf(ex.getRequestHeaders().getFirst("Stripe-Version")),
				"idempotency", String.valueOf(ex.getRequestHeaders().getFirst("Idempotency-Key"))));
		Object[] a = ANSWERS.containsKey(key) ? ANSWERS.get(key) : defaultAnswer(ex.getRequestMethod(), path);
		byte[] out = ((String) a[1]).getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", "application/json");
		ex.sendResponseHeaders((Integer) a[0], out.length);
		ex.getResponseBody().write(out);
		ex.close();
	}

	static Object[] defaultAnswer(String method, String path) {
		int n = IDS.incrementAndGet();
		if (method.equals("POST") && path.equals("/v1/payment_intents")) {
			return new Object[] { 200, "{\"id\":\"pi_%d\",\"client_secret\":\"pi_%d_secret_x\"}".formatted(n, n) };
		}
		if (method.equals("POST") && path.endsWith("/capture")) {
			return new Object[] { 200, """
					{"id":"pi","status":"succeeded","latest_charge":{"id":"ch_1",
					 "balance_transaction":{"id":"txn_1","fee":1290,"currency":"mad","exchange_rate":null}}}""" };
		}
		if (method.equals("POST") && path.equals("/v1/refunds")) {
			return new Object[] { 200, "{\"id\":\"re_%d\",\"status\":\"succeeded\"}".formatted(n) };
		}
		if (method.equals("GET") && path.startsWith("/v1/payment_intents/")) {
			return new Object[] { 200, """
					{"id":"pi","latest_charge":{"payment_method_details":{"card":{"capture_before":%d}}}}"""
				.formatted(CAPTURE_BEFORE) };
		}
		return new Object[] { 200, "{\"id\":\"pi\",\"status\":\"canceled\"}" };
	}

	@DynamicPropertySource
	static void stripe(DynamicPropertyRegistry registry) {
		registry.add("marocsphere.payments.provider", () -> "stripe");
		registry.add("marocsphere.payments.stripe.secret-key", () -> KEY);
		registry.add("marocsphere.payments.stripe.webhook-secret", () -> WEBHOOK_SECRET);
		registry.add("marocsphere.payments.stripe.api-base", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
	}

	@AfterAll
	static void stop() {
		SERVER.stop(0);
	}

	@BeforeEach
	void reset() {
		ANSWERS.clear();
		RECEIVED.clear();
	}

	List<Map<String, String>> calls(String call) {
		synchronized (RECEIVED) {
			return RECEIVED.stream().filter(r -> r.get("call").equals(call)).toList();
		}
	}

	ResultActions webhook(String payload) throws Exception {
		return webhook(payload, StripeSignature.header(payload, WEBHOOK_SECRET, Instant.now().getEpochSecond()));
	}

	ResultActions webhook(String payload, String signature) throws Exception {
		return mvc.perform(post("/api/webhooks/stripe").contentType(MediaType.APPLICATION_JSON)
			.header("Stripe-Signature", signature)
			.content(payload));
	}

	static String event(String id, String type, String object) {
		return "{\"id\":\"%s\",\"object\":\"event\",\"type\":\"%s\",\"data\":{\"object\":%s}}".formatted(id, type, object);
	}

	/** Booked: the intent is made at the stand-in. Returns the reservation id. */
	String booked() throws Exception {
		return read(book(client, "WORKSHOP", productId, at("09:00"), 2, null).andExpect(status().isCreated()),
				"$.data.reservation.id");
	}

	String authorized() throws Exception {
		String id = booked();
		String intent = paymentOf(id).getProviderIntentId();
		webhook(event("evt_auth_" + id, "payment_intent.amount_capturable_updated",
				"{\"id\":\"%s\",\"amount_capturable\":40000}".formatted(intent))).andExpect(status().isOk());
		return id;
	}

	@Test
	void bookingCreatesAManualCaptureIntentAtStripe() throws Exception {
		String id = booked();
		Payment payment = paymentOf(id);
		assertThat(payment.getProvider()).isEqualTo("stripe");
		assertThat(payment.getProviderIntentId()).startsWith("pi_");
		Map<String, String> sent = calls("POST /v1/payment_intents").getFirst();
		assertThat(sent.get("auth")).isEqualTo("Bearer " + KEY);
		assertThat(sent.get("version")).isEqualTo("2024-06-20");
		assertThat(sent.get("idempotency")).as("a retry for this booking gets the same intent")
			.isEqualTo("booking-" + id);
		assertThat(sent.get("body")).contains("amount=40000", "currency=mad", "capture_method=manual",
				"automatic_payment_methods%5Benabled%5D=true", "metadata%5BpaymentId%5D=" + payment.getId(),
				"metadata%5Bpurpose%5D=BOOKING");
	}

	@Test
	void theWebhookAuthorisesThenAcceptingCapturesAndRecordsTheFee() throws Exception {
		String id = authorized();
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.AWAITING_CONFIRMATION);
		assertThat(reservation(id).getCaptureBefore()).isEqualTo(Instant.ofEpochSecond(CAPTURE_BEFORE));
		assertThat(calls("GET /v1/payment_intents/" + paymentOf(id).getProviderIntentId()).getFirst().get("query"))
			.isEqualTo("expand%5B%5D=latest_charge");

		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		Payment payment = paymentOf(id);
		assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CAPTURED);
		assertThat(payment.getFee()).isEqualTo(new Payment.Fee(1290, "MAD", null));
		Map<String, String> capture = calls("POST /v1/payment_intents/" + payment.getProviderIntentId() + "/capture")
			.getFirst();
		assertThat(capture.get("body")).contains("amount_to_capture=40000",
				"expand%5B%5D=latest_charge.balance_transaction");
		assertThat(capture.get("idempotency")).isEqualTo("capture-" + payment.getProviderIntentId());
	}

	@Test
	void aReplayedEventChangesNothingAndAForgedOneIsRefused() throws Exception {
		String id = booked();
		String intent = paymentOf(id).getProviderIntentId();
		String payload = event("evt_replay", "payment_intent.amount_capturable_updated",
				"{\"id\":\"%s\"}".formatted(intent));
		webhook(payload).andExpect(status().isOk()).andExpect(jsonPath("$.data.result").value("PROCESSED"));
		webhook(payload).andExpect(status().isOk()).andExpect(jsonPath("$.data.result").value("DUPLICATE"));
		assertThat(mongo.findById("evt_replay", WebhookEvent.class).getStatus()).isEqualTo(WebhookEvent.Status.PROCESSED);

		String forged = event("evt_forged", "payment_intent.canceled", "{\"id\":\"%s\"}".formatted(intent));
		webhook(forged, StripeSignature.header(forged, "whsec_wrong", Instant.now().getEpochSecond()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("WEBHOOK_SIGNATURE_INVALID"));
		webhook(forged, StripeSignature.header(forged, WEBHOOK_SECRET, Instant.now().minusSeconds(600).getEpochSecond()))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/webhooks/stripe").contentType(MediaType.APPLICATION_JSON).content(forged))
			.andExpect(status().isBadRequest());
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.AWAITING_CONFIRMATION);
		assertThat(mongo.findById("evt_forged", WebhookEvent.class)).isNull();
	}

	@Test
	void aDeclinedCardExpiresTheBooking() throws Exception {
		String id = booked();
		webhook(event("evt_fail", "payment_intent.payment_failed", """
				{"id":"%s","last_payment_error":{"message":"Your card has insufficient funds."}}"""
			.formatted(paymentOf(id).getProviderIntentId()))).andExpect(status().isOk());
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.FAILED);
		assertThat(paymentOf(id).getFailureReason()).isEqualTo("Your card has insufficient funds.");
	}

	@Test
	void aRefundMadeInStripesDashboardIsRecordedOnce() throws Exception {
		String id = authorized();
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isOk());
		String intent = paymentOf(id).getProviderIntentId();
		String refunded = event("evt_refund", "charge.refunded", """
				{"id":"ch_1","payment_intent":"%s","amount_refunded":10000,"refunds":{"data":[{"id":"re_dash"}]}}"""
			.formatted(intent));
		webhook(refunded).andExpect(status().isOk());
		Payment payment = paymentOf(id);
		assertThat(payment.getAmountRefunded()).isEqualTo(10_000L);
		assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
		assertThat(payment.getRefunds()).extracting(Payment.Refund::id).containsExactly("re_dash");

		// The same total again (Stripe resends charge.refunded with the full amount): nothing new.
		webhook(event("evt_refund_2", "charge.refunded", """
				{"id":"ch_1","payment_intent":"%s","amount_refunded":10000,"refunds":{"data":[{"id":"re_dash"}]}}"""
			.formatted(intent))).andExpect(status().isOk());
		assertThat(paymentOf(id).getRefunds()).hasSize(1);
	}

	@Test
	void eventsAboutOtherPaymentsOrOfOtherTypesAreIgnored() throws Exception {
		webhook(event("evt_other", "payment_intent.amount_capturable_updated", "{\"id\":\"pi_not_ours\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.result").value("IGNORED"));
		webhook(event("evt_type", "customer.created", "{\"id\":\"cus_1\"}")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.result").value("IGNORED"));
	}

	@Test
	void aStripeErrorLeavesTheBookingAsItWas() throws Exception {
		String id = authorized();
		String intent = paymentOf(id).getProviderIntentId();
		ANSWERS.put("POST /v1/payment_intents/" + intent + "/capture", new Object[] { 402,
				"{\"error\":{\"type\":\"card_error\",\"code\":\"charge_expired_for_capture\",\"message\":\"expired\"}}" });
		postAs(artisan, "/api/artisan/reservations/" + id + "/accept", null).andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("PAYMENT_UNAVAILABLE"))
			.andExpect(jsonPath("$.error.message").value(org.hamcrest.Matchers.not(
					org.hamcrest.Matchers.containsString(KEY))));
		assertThat(reservation(id).getStatus()).isEqualTo(ReservationStatus.AWAITING_CONFIRMATION);
		assertThat(paymentOf(id).getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
	}

	@Test
	void theFakeConfirmEndpointDoesNotExistWithStripe() throws Exception {
		postAs(null, "/api/public/fake-payments/confirm", "{\"clientSecret\":\"x\"}").andExpect(status().isNotFound());
	}
}
