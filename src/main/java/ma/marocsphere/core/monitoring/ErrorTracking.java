package ma.marocsphere.core.monitoring;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import io.sentry.Sentry;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import io.sentry.protocol.Message;
import io.sentry.protocol.SentryException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import ma.marocsphere.config.AppProperties;
import ma.marocsphere.config.MonitoringProperties;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * The link to the error service (launch plan P1.13, D-85): GlitchTip on our server, reached with Sentry's library.
 * Only the HTTP API reports, never a command. What leaves is an error, its stack, the {@code requestId} and the
 * environment: no request content, header, cookie or account, and every text goes through {@link PersonalData}.
 */
@Component
@ConditionalOnWebApplication
public class ErrorTracking {

	private static final org.slf4j.Logger log = LoggerFactory.getLogger(ErrorTracking.class);

	private static final Duration ANSWERS_WITHIN = Duration.ofSeconds(10);

	private final MonitoringProperties monitoring;
	private final AppProperties app;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(ANSWERS_WITHIN).build();
	private final ErrorAppender appender = new ErrorAppender();

	public ErrorTracking(MonitoringProperties monitoring, AppProperties app) {
		this.monitoring = monitoring;
		this.app = app;
	}

	@PostConstruct
	void start() {
		if (!monitoring.tracksErrors()) {
			return;
		}
		SentryOptions options = new SentryOptions();
		options.setDsn(monitoring.errorsDsn());
		options.setEnvironment(app.environment());
		options.addInAppInclude("ma.marocsphere");
		options.setSendDefaultPii(false);
		options.setAttachServerName(false);
		options.setAttachStacktrace(false);
		options.setMaxBreadcrumbs(0);
		options.setSendModules(false);
		options.setSendClientReports(false);
		options.setEnableAutoSessionTracking(false);
		options.setBeforeSend((event, hint) -> clean(event));
		Sentry.init(options);

		LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
		appender.setContext(context);
		appender.start();
		root(context).addAppender(appender);
	}

	@PreDestroy
	void stop() {
		if (appender.isStarted()) {
			root((LoggerContext) LoggerFactory.getILoggerFactory()).detachAppender(appender);
			appender.stop();
			Sentry.close();
		}
	}

	/**
	 * Whether the error service works now and takes what we send: it accepts an empty message, and refuses it when the
	 * key or the project is wrong. Without an error service there is nothing to wait for, unless a sign of life is
	 * expected: it would say that somebody watches.
	 */
	public boolean answers() {
		if (!monitoring.tracksErrors()) {
			return !monitoring.hasHeartbeat();
		}
		return get(monitoring.errorsHealth()) && call(HttpRequest.newBuilder(monitoring.errorsIntake())
			.header("Content-Type", "application/x-sentry-envelope")
			.header("X-Sentry-Auth", "Sentry sentry_version=7, sentry_key=" + monitoring.errorsKey())
			.POST(HttpRequest.BodyPublishers.ofString("{}\n")));
	}

	/** Tells Better Stack that errors and jobs are being watched. True when it took the call, or none is expected. */
	public boolean sendHeartbeat() {
		return !monitoring.hasHeartbeat() || get(URI.create(monitoring.heartbeatUrl()));
	}

	private boolean get(URI address) {
		return call(HttpRequest.newBuilder(address).GET());
	}

	private boolean call(HttpRequest.Builder builder) {
		HttpRequest request = builder.timeout(ANSWERS_WITHIN).build();
		try {
			int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
			if (status / 100 != 2) {
				log.warn("{} answered {}", request.uri().getHost(), status);
			}
			return status / 100 == 2;
		}
		catch (IOException ex) {
			log.warn("no answer from {}: {}", request.uri().getHost(), ex.toString());
			return false;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	static SentryEvent clean(SentryEvent event) {
		event.setUser(null);
		event.setRequest(null);
		Message message = event.getMessage();
		if (message != null) {
			message.setFormatted(PersonalData.mask(message.getFormatted()));
		}
		if (event.getFingerprints() != null) {
			event.setFingerprints(event.getFingerprints().stream().map(PersonalData::mask).toList());
		}
		if (event.getExceptions() != null) {
			for (SentryException exception : event.getExceptions()) {
				exception.setValue(PersonalData.mask(exception.getValue()));
			}
		}
		return event;
	}

	private static Logger root(LoggerContext context) {
		return context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
	}
}
