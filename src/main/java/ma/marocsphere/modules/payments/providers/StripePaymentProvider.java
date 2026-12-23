package ma.marocsphere.modules.payments.providers;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ma.marocsphere.config.PaymentProperties;
import ma.marocsphere.modules.payments.models.Payment;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * {@code PAYMENT_PROVIDER=stripe} (3.12, D-67): Stripe's REST API, called with the JDK's HTTP
 * client (form-encoded, as Stripe takes it) rather than {@code stripe-java}: five calls do not
 * need the library. The API version is pinned ({@code STRIPE_API_VERSION}) so a Stripe upgrade
 * never changes what the code reads.
 *
 * <p>The secret key never appears in a log or an exception message.
 */
@Component
@ConditionalOnProperty(name = "marocsphere.payments.provider", havingValue = "stripe")
public class StripePaymentProvider implements PaymentProvider {

	/** When Stripe does not say (it always does for cards): its usual 7 days, minus one for safety. */
	static final Duration DEFAULT_HOLD = Duration.ofDays(6);

	private final PaymentProperties.Stripe props;
	private final ObjectMapper json;
	private final Clock clock;
	private final HttpClient http;

	public StripePaymentProvider(PaymentProperties properties, ObjectMapper json, Clock clock) {
		this.props = properties.stripe();
		this.json = json;
		this.clock = clock;
		this.http = HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(props.connectTimeout())
			.followRedirects(HttpClient.Redirect.NEVER)
			.build();
	}

	/** A Stripe answer other than 2xx, or no answer. The message is safe to log. */
	public static class StripeException extends RuntimeException {

		public StripeException(String message) {
			super(message);
		}
	}

	@Override
	public String name() {
		return "stripe";
	}

	@Override
	public Intent createIntent(IntentRequest request) {
		List<String[]> form = new ArrayList<>();
		form.add(pair("amount", Long.toString(request.amount())));
		form.add(pair("currency", request.currency().toLowerCase(Locale.ROOT)));
		form.add(pair("capture_method", request.captureMethod() == CaptureMethod.MANUAL ? "manual" : "automatic"));
		form.add(pair("automatic_payment_methods[enabled]", "true"));
		request.metadata().forEach((k, v) -> form.add(pair("metadata[" + k + "]", v)));
		JsonNode pi = post("/v1/payment_intents", form, request.idempotencyKey());
		return new Intent(text(pi, "id"), text(pi, "client_secret"));
	}

	@Override
	public Captured capture(String intentId, long amount) {
		JsonNode pi = post("/v1/payment_intents/" + path(intentId) + "/capture",
				List.of(pair("amount_to_capture", Long.toString(amount)),
						pair("expand[]", "latest_charge.balance_transaction")),
				"capture-" + intentId);
		return new Captured(fee(pi));
	}

	@Override
	public Payment.Fee fee(String intentId) {
		return fee(send(HttpRequest.newBuilder(uri("/v1/payment_intents/" + path(intentId)
				+ "?expand%5B%5D=latest_charge.balance_transaction")).GET()));
	}

	/** The fee on the intent's charge, read from its expanded balance transaction; null if absent. */
	private static Payment.Fee fee(JsonNode pi) {
		JsonNode bt = pi.path("latest_charge").path("balance_transaction");
		if (!bt.isObject() || !bt.path("fee").isNumber()) {
			return null;
		}
		JsonNode rate = bt.path("exchange_rate");
		return new Payment.Fee(bt.path("fee").asLong(), bt.path("currency").asString("").toUpperCase(Locale.ROOT),
				rate.isNumber() ? rate.decimalValue() : null);
	}

	@Override
	public void cancel(String intentId) {
		post("/v1/payment_intents/" + path(intentId) + "/cancel", List.of(), "cancel-" + intentId);
	}

	@Override
	public String refund(String intentId, long amount, String idempotencyKey) {
		JsonNode refund = post("/v1/refunds",
				List.of(pair("payment_intent", intentId), pair("amount", Long.toString(amount))), idempotencyKey);
		return text(refund, "id");
	}

	@Override
	public Instant captureBefore(String intentId) {
		JsonNode pi = send(HttpRequest.newBuilder(uri("/v1/payment_intents/" + path(intentId)
				+ "?expand%5B%5D=latest_charge")).GET());
		JsonNode before = pi.path("latest_charge").path("payment_method_details").path("card").path("capture_before");
		return before.isNumber() ? Instant.ofEpochSecond(before.asLong()) : clock.instant().plus(DEFAULT_HOLD);
	}

	// ── HTTP ─────────────────────────────────────────────────────────────────

	private JsonNode post(String path, List<String[]> form, String idempotencyKey) {
		HttpRequest.Builder req = HttpRequest.newBuilder(uri(path))
			.header("Content-Type", "application/x-www-form-urlencoded")
			.POST(HttpRequest.BodyPublishers.ofString(encode(form)));
		if (idempotencyKey != null) {
			req.header("Idempotency-Key", idempotencyKey);
		}
		return send(req);
	}

	private JsonNode send(HttpRequest.Builder req) {
		HttpRequest request = req.header("Authorization", "Bearer " + props.secretKey())
			.header("Stripe-Version", props.apiVersion())
			.timeout(props.timeout())
			.build();
		HttpResponse<String> res;
		try {
			res = http.send(request, HttpResponse.BodyHandlers.ofString());
		}
		catch (IOException ex) {
			throw new StripeException("Stripe did not answer " + request.method() + " " + request.uri().getPath()
					+ ": " + ex.getClass().getSimpleName());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new StripeException("interrupted while calling Stripe");
		}
		JsonNode body;
		try {
			body = json.readTree(res.body());
		}
		catch (JacksonException ex) {
			throw new StripeException("Stripe answered " + res.statusCode() + " with something other than JSON");
		}
		if (res.statusCode() / 100 != 2) {
			JsonNode error = body.path("error");
			throw new StripeException("Stripe answered " + res.statusCode() + " to " + request.method() + " "
					+ request.uri().getPath() + ": " + error.path("type").asString("?") + " "
					+ error.path("code").asString("") + " " + error.path("message").asString(""));
		}
		return body;
	}

	private URI uri(String path) {
		String base = props.apiBase().endsWith("/") ? props.apiBase().substring(0, props.apiBase().length() - 1)
				: props.apiBase();
		return URI.create(base + path);
	}

	private static String path(String id) {
		return URLEncoder.encode(id, StandardCharsets.UTF_8);
	}

	private static String[] pair(String key, String value) {
		return new String[] { key, value };
	}

	static String encode(List<String[]> form) {
		StringBuilder sb = new StringBuilder();
		for (String[] p : form) {
			if (!sb.isEmpty()) {
				sb.append('&');
			}
			sb.append(URLEncoder.encode(p[0], StandardCharsets.UTF_8)).append('=')
				.append(URLEncoder.encode(p[1], StandardCharsets.UTF_8));
		}
		return sb.toString();
	}

	private static String text(JsonNode node, String field) {
		JsonNode n = node.path(field);
		if (!n.isString() || n.asString().isBlank()) {
			throw new StripeException("Stripe's answer has no " + field);
		}
		return n.asString();
	}
}
