package ma.marocsphere.modules.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import ma.marocsphere.config.FxProperties;
import ma.marocsphere.modules.fx.models.FxRates;
import ma.marocsphere.modules.fx.services.FxService;
import ma.marocsphere.modules.fx.sources.FxRateSource;
import ma.marocsphere.modules.fx.sources.UrlFxRateSource;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import tools.jackson.databind.json.JsonMapper;

/** {@code GET /api/public/fx-rates} and the rate sources (3.13, ADR-002 D-9, D-39). */
class FxTests extends ApiTest {

	@Autowired
	FxService fx;

	@Test
	void noRatesUntilFetchedThenTheFakeOnesUntilTheyAreOld() throws Exception {
		mvc.perform(get("/api/public/fx-rates")).andExpect(status().isOk()).andExpect(jsonPath("$.data").doesNotExist());
		assertThat(fx.refreshIfDue()).isTrue();
		assertThat(fx.refreshIfDue()).as("asked at most once a day").isFalse();
		mvc.perform(get("/api/public/fx-rates")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.base").value("MAD"))
			.andExpect(jsonPath("$.data.rates.EUR").value(0.0905))
			.andExpect(jsonPath("$.data.rates.USD").value(0.0968))
			.andExpect(jsonPath("$.data.attribution").doesNotExist());
		mongo.updateFirst(Query.query(Criteria.where("_id").is(FxRates.ID)),
				new Update().set("fetchedAt", Instant.now().minus(Duration.ofHours(73))), FxRates.class);
		mvc.perform(get("/api/public/fx-rates")).andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	void theUrlSourceReadsExchangeRateApisShape() throws IOException {
		AtomicReference<String> body = new AtomicReference<>("""
				{"result":"success","base_code":"MAD","time_last_update_unix":1766448001,
				 "rates":{"MAD":1,"EUR":0.090513,"USD":0.096804,"GBP":0.0791}}""");
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/v6/latest/MAD", ex -> {
			byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(200, bytes.length);
			ex.getResponseBody().write(bytes);
			ex.close();
		});
		server.start();
		try {
			UrlFxRateSource source = new UrlFxRateSource(new FxProperties(FxProperties.Provider.URL,
					"http://127.0.0.1:" + server.getAddress().getPort() + "/v6/latest/MAD", Duration.ofSeconds(2)),
					JsonMapper.builder().build());
			FxRateSource.Fetched f = source.fetch();
			assertThat(f.rates()).containsOnlyKeys("EUR", "USD");
			assertThat(f.rates().get("EUR")).isEqualByComparingTo("0.090513");
			assertThat(f.updatedAt()).isEqualTo(Instant.ofEpochSecond(1766448001));

			body.set("{\"result\":\"error\",\"error-type\":\"unsupported-code\"}");
			assertThatThrownBy(source::fetch).hasMessageContaining("rates from MAD");
			body.set("{\"result\":\"success\",\"base_code\":\"MAD\",\"rates\":{\"EUR\":0.09}}");
			assertThatThrownBy(source::fetch).hasMessageContaining("USD");
		}
		finally {
			server.stop(0);
		}
	}
}
