package ma.marocsphere.modules.fx.sources;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import ma.marocsphere.config.FxProperties;
import ma.marocsphere.modules.fx.services.FxService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * A JSON feed of rates against MAD at {@code FX_RATES_URL}, in ExchangeRate-API's shape:
 * {@code result} "success", {@code base_code} "MAD", {@code rates.EUR}, {@code rates.USD},
 * {@code time_last_update_unix}. Its open endpoint changes once a day and limits how often it is
 * asked; the job asks at most once a day.
 */
@Component
@ConditionalOnProperty(name = "marocsphere.fx.provider", havingValue = "url")
public class UrlFxRateSource implements FxRateSource {

	private final FxProperties properties;
	private final ObjectMapper json;
	private final HttpClient http;

	public UrlFxRateSource(FxProperties properties, ObjectMapper json) {
		this.properties = properties;
		this.json = json;
		this.http = HttpClient.newBuilder()
			.connectTimeout(properties.timeout())
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	}

	@Override
	public String name() {
		return "url";
	}

	@Override
	public Fetched fetch() {
		HttpRequest req = HttpRequest.newBuilder(URI.create(properties.ratesUrl()))
			.timeout(properties.timeout())
			.header("Accept", "application/json")
			.GET()
			.build();
		HttpResponse<String> res;
		try {
			res = http.send(req, HttpResponse.BodyHandlers.ofString());
		}
		catch (IOException ex) {
			throw new IllegalStateException("the rates feed did not answer: " + ex.getMessage(), ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted while asking the rates feed", ex);
		}
		if (res.statusCode() != 200) {
			throw new IllegalStateException("the rates feed answered HTTP " + res.statusCode());
		}
		JsonNode body = json.readTree(res.body());
		if (!"success".equals(body.path("result").asString(""))
				|| !"MAD".equalsIgnoreCase(body.path("base_code").asString(""))) {
			throw new IllegalStateException("the rates feed did not answer rates from MAD");
		}
		Map<String, BigDecimal> rates = new LinkedHashMap<>();
		for (String code : FxService.CURRENCIES) {
			JsonNode rate = body.path("rates").path(code);
			if (!rate.isNumber() || rate.decimalValue().signum() <= 0) {
				throw new IllegalStateException("the rates feed has no " + code + " rate");
			}
			rates.put(code, rate.decimalValue());
		}
		JsonNode updated = body.path("time_last_update_unix");
		return new Fetched(rates, updated.isNumber() ? Instant.ofEpochSecond(updated.asLong()) : null);
	}
}
