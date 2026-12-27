package ma.marocsphere.core.monitoring;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.AppenderBase;
import io.sentry.Sentry;
import io.sentry.SentryEvent;
import io.sentry.SentryLevel;
import io.sentry.protocol.Message;

/**
 * Every {@code ERROR} log line becomes an event of the error service, with the {@code requestId} or the job it
 * belongs to. Sending happens on the library's own thread: a service that is away never slows a request.
 */
class ErrorAppender extends AppenderBase<ILoggingEvent> {

	/** The tag, and the logging context key, of the request and of the job. */
	static final List<String> TAGS = List.of("requestId", "job");

	@Override
	protected void append(ILoggingEvent line) {
		if (!line.getLevel().isGreaterOrEqual(Level.ERROR) || line.getLoggerName().startsWith("io.sentry")) {
			return;
		}
		SentryEvent event = new SentryEvent(Date.from(line.getInstant()));
		event.setLevel(SentryLevel.ERROR);
		event.setLogger(line.getLoggerName());
		event.setTag("app", "api");
		TAGS.forEach(tag -> {
			String value = line.getMDCPropertyMap().get(tag);
			if (value != null) {
				event.setTag(tag, value);
			}
		});
		Message message = new Message();
		message.setFormatted(line.getFormattedMessage());
		event.setMessage(message);
		if (line.getThrowableProxy() instanceof ThrowableProxy proxy) {
			event.setThrowable(proxy.getThrowable());
		}
		// What counts as one problem. GlitchTip warns of a problem once, until it is marked resolved: a job that
		// fails is a new one each day, or the failure of next month would be silent. For the rest, the same
		// sentence about another booking is the same problem.
		String job = line.getMDCPropertyMap().get("job");
		if (job != null) {
			String day = LocalDate.ofInstant(line.getInstant(), ZoneOffset.UTC).toString();
			event.setFingerprints(List.of(line.getLoggerName(), line.getMessage(), job, day));
		}
		else {
			event.setFingerprints(List.of(line.getLoggerName(), line.getMessage(), cause(event.getThrowable())));
		}
		Sentry.captureEvent(event);
	}

	/** What failed and where in our code, without the words: they name one record. */
	private static String cause(Throwable error) {
		StringBuilder text = new StringBuilder();
		String place = "";
		int depth = 0;
		for (Throwable t = error; t != null && depth < 10; t = t.getCause(), depth++) {
			text.append(t.getClass().getName()).append(' ');
			for (StackTraceElement call : t.getStackTrace()) {
				if (place.isEmpty() && call.getClassName().startsWith("ma.marocsphere.")) {
					place = call.getClassName() + "." + call.getMethodName();
				}
			}
		}
		return text + place;
	}
}
