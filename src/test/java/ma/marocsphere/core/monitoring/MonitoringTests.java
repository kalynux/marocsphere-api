package ma.marocsphere.core.monitoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import ma.marocsphere.api.RequestIdFilter;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobCheck;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MonitoringStandIn;
import ma.marocsphere.support.MovingClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** What reaches the error service and Better Stack (P1.13, D-85), read from a stand-in that receives it. */
@Import(MovingClock.Config.class)
// The link to the error service belongs to the whole process: closed before other tests run.
@DirtiesContext
@ExtendWith(OutputCaptureExtension.class)
class MonitoringTests extends ApiTest {

	static final MonitoringStandIn SERVICE = new MonitoringStandIn();

	@DynamicPropertySource
	static void settings(DynamicPropertyRegistry registry) {
		registry.add("marocsphere.monitoring.errors-dsn", SERVICE::dsn);
		registry.add("marocsphere.monitoring.heartbeat-url", SERVICE::heartbeatUrl);
		registry.add("marocsphere.limits.error-reports", () -> "3/10m");
		registry.add("marocsphere.limits.error-reports-total", () -> "8/1h");
	}

	@Autowired
	JobRuns runs;

	@Autowired
	JobCheck check;

	@Autowired
	ErrorTracking errors;

	@Autowired
	MovingClock clock;

	@BeforeEach
	void empty() {
		SERVICE.reset();
		clock.reset();
	}

	private static String onlyEvent() {
		await().atMost(Duration.ofSeconds(10)).until(() -> !SERVICE.events.isEmpty());
		assertThat(SERVICE.events).hasSize(1);
		return SERVICE.events.getFirst();
	}

	private static String report(String app) {
		return """
				{"app":"%s","name":"TypeError","message":"no title for amina@example.com",
				 "stack":"at open (https://www.example.com/main-AB12CD34.js?t=secret:10:20)",
				 "page":"/reset-password?x=1#SecretOfTheLink","requestId":"req-42","release":"sha-1a2b3c4"}""".formatted(app);
	}

	@Test
	void anUnexpectedErrorOfTheApiArrivesWithItsRequestIdAndNothingOfTheRequest() throws Exception {
		mvc.perform(get("/api/public/_test/boom").queryParam("email", "amina@example.com")
			.header("X-Request-Id", "req-7")
			.header("Cookie", "ms_session=secret-cookie")
			.header("User-Agent", "agent-of-amina")).andExpect(status().isInternalServerError());

		assertThat(onlyEvent()).contains("\"requestId\":\"req-7\"", "\"app\":\"api\"", "\"environment\":\"test\"",
				"IllegalStateException", "TestEndpoints")
			.doesNotContain("amina", "secret-cookie", "ms_session", "User-Agent");
	}

	/** The sentence is also what groups the errors: it leaves twice. */
	@Test
	void aSentenceBuiltByALibraryIsMaskedEverywhere() {
		LoggerFactory.getLogger("some.library").error("no answer for amina@example.com");
		assertThat(onlyEvent()).contains("no answer for [email]").doesNotContain("amina");
	}

	@Test
	void anErrorOfAnAppIsInTheLogToo(CapturedOutput output) throws Exception {
		postAs(null, "/api/public/error-reports", report("PARTNER")).andExpect(status().isOk());
		assertThat(output).contains("PARTNER").contains("no title for [email]").contains("req-42").doesNotContain("amina@");
	}

	/** Security reads the database before any controller: what fails there is logged with the requestId too. */
	@Test
	void anErrorBeforeTheControllersArrivesWithItsRequestId() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/account/me");
		request.addHeader("X-Request-Id", "req-9");
		MockHttpServletResponse response = new MockHttpServletResponse();
		new RequestIdFilter().doFilter(request, response, (req, res) -> {
			throw new IllegalStateException("no database");
		});
		assertThat(response.getStatus()).isEqualTo(500);
		assertThat(onlyEvent()).contains("\"requestId\":\"req-9\"", "no database");
	}

	@Test
	void theSameErrorOnAnotherRecordIsTheSameProblem() throws Exception {
		var log = LoggerFactory.getLogger("some.service");
		for (String id : new String[] { "64f0c2a19be3d1a2b3c4d5e6", "64f0c2a19be3d1a2b3c4d5e7" }) {
			log.error("failed on {}", id, new IllegalStateException("payment " + id + " is FAILED"));
		}
		await().atMost(Duration.ofSeconds(10)).until(() -> SERVICE.events.size() == 2);
		assertThat(SERVICE.events.stream().map(MonitoringTests::fingerprint).distinct()).hasSize(1);
	}

	private static String fingerprint(String event) {
		return event.replaceAll("(?s).*(\"fingerprint\":\\[[^\\]]*\\]).*", "$1");
	}

	@Test
	void whatACallerDidWrongIsNoError() throws Exception {
		mvc.perform(get("/api/public/_test/conflict")).andExpect(status().isConflict());
		getAs(null, "/api/client/_test/me").andExpect(status().isUnauthorized());
		mvc.perform(get("/api/public/_test/left"));
		runs.run(Job.MAIL_SEND, () -> {
			throw new IllegalStateException("the last one sent");
		});
		assertThat(onlyEvent()).contains("the last one sent");
	}

	@ParameterizedTest
	@EnumSource(AppErrorReport.App.class)
	void anErrorOfEachAppArrivesWithoutPersonalData(AppErrorReport.App app) throws Exception {
		postAs(null, "/api/public/error-reports", report(app.name())).andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true));

		assertThat(onlyEvent())
			.contains("\"app\":\"" + app.name().toLowerCase().replace('_', '-') + "\"", "\"requestId\":\"req-42\"",
					"\"release\":\"sha-1a2b3c4\"", "\"transaction\":\"/reset-password\"", "TypeError", "no title for [email]",
					"\"lineno\":10")
			.doesNotContain("amina", "SecretOfTheLink", "t=secret");
	}

	@Test
	void aSignedInPersonReportsLikeAnyone() throws Exception {
		postAs(user(Role.ARTISAN), "/api/public/error-reports", report("PARTNER")).andExpect(status().isOk());
		assertThat(onlyEvent()).contains("\"app\":\"partner\"");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"app\":\"LANDING\"}", "{\"app\":\"LANDING\",\"name\":\"\"}",
			"{\"app\":\"OTHER\",\"name\":\"Error\"}", "{\"app\":\"ADMIN\",\"name\":\"E\",\"requestId\":\"a b\"}", "not json" })
	void aReportOutsideTheFormIsRefused(String json) throws Exception {
		postAs(null, "/api/public/error-reports", json).andExpect(status().isBadRequest());
	}

	@Test
	void reportsAreLimitedPerAddressAndForEverybody() throws Exception {
		for (int i = 0; i < 3; i++) {
			reportFrom("203.0.113.1").andExpect(status().isOk());
		}
		reportFrom("203.0.113.1").andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
		for (int i = 0; i < 5; i++) {
			reportFrom("203.0.113." + (10 + i)).andExpect(status().isOk());
		}
		reportFrom("203.0.113.99").andExpect(status().isTooManyRequests());
	}

	private org.springframework.test.web.servlet.ResultActions reportFrom(String address) throws Exception {
		return mvc.perform(withJson(post("/api/public/error-reports"), report("LANDING")).header("X-Forwarded-For", address));
	}

	@Test
	void aFailedJobArrivesUnderItsNameAsANewProblemEachDay() {
		runs.run(Job.SHIPMENTS_TRACK, () -> JobRuns.itemFailed("shipment-1", new IllegalStateException("carrier away")));
		assertThat(onlyEvent()).contains("\"job\":\"shipments-track\"", "carrier away", "shipment-1")
			.containsPattern("\"fingerprint\":\\[[^\\]]*\"shipments-track\",\"\\d{4}-\\d{2}-\\d{2}\"\\]");
	}

	@Test
	void theSignOfLifeStopsWithTheErrorService() {
		check.check(clock.instant());
		assertThat(SERVICE.heartbeats).hasValue(1);

		SERVICE.healthy = false;
		check.check(clock.instant());
		assertThat(SERVICE.heartbeats).hasValue(1);

		// It works, but refuses what we send.
		SERVICE.healthy = true;
		SERVICE.acceptsKey = false;
		check.check(clock.instant());
		assertThat(SERVICE.heartbeats).hasValue(1);
	}

	@Test
	void aLateJobIsToldOnceTheErrorServiceIsBack() {
		JobCheck check = new JobCheck(mongo, errors, clock, new AppProperties("test"));
		check.check(clock.instant());
		clock.forward(Duration.ofDays(1));
		SERVICE.healthy = false;
		check.check(clock.instant());

		SERVICE.reset();
		check.check(clock.instant());
		await().atMost(Duration.ofSeconds(10))
			.untilAsserted(() -> assertThat(SERVICE.events).anySatisfy(e -> assertThat(e).contains("a job is late", "\"job\":\"mail-send\"")));
	}
}
