package ma.marocsphere.core.monitoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.sentry.Sentry;
import io.sentry.SentryEvent;
import io.sentry.SentryLevel;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.SentryStackFrame;
import io.sentry.protocol.SentryStackTrace;
import org.springframework.stereotype.Service;

/**
 * Passes the errors of the apps on to the error service (launch plan P1.13, D-85), so that it never sees a visitor's
 * internet address. Without an error service, they are dropped.
 */
@Service
public class AppErrors {

	/** {@code at name (address:line:column)} (Chrome, Edge, Node) or {@code name@address:line:column} (Firefox, Safari). */
	private static final Pattern FRAME = Pattern
		.compile("^\\s*(?:at (?:(.{1,300}?) \\()?|([^@]{0,300})@)(\\S{1,1000}?):(\\d{1,9}):(\\d{1,9})\\)?\\s*$");

	private static final int MAX_FRAMES = 50;

	public void report(AppErrorReport report) {
		SentryException exception = new SentryException();
		exception.setType(PersonalData.mask(report.name()));
		exception.setValue(report.message());
		List<SentryStackFrame> frames = frames(report.stack());
		if (!frames.isEmpty()) {
			exception.setStacktrace(new SentryStackTrace(frames));
		}

		SentryEvent event = new SentryEvent();
		event.setLevel(SentryLevel.ERROR);
		event.setPlatform("javascript");
		event.setExceptions(List.of(exception));
		event.setTag("app", report.app().name().toLowerCase(Locale.ROOT).replace('_', '-'));
		if (report.page() != null) {
			event.setTransaction(PersonalData.mask(report.page().split("[?#]", 2)[0]));
		}
		if (report.requestId() != null) {
			event.setTag("requestId", report.requestId());
		}
		if (report.release() != null) {
			event.setRelease(report.release());
		}
		Sentry.captureEvent(event);
	}

	/** Oldest call first, as the error service expects. A line that is no call is left out. */
	static List<SentryStackFrame> frames(String stack) {
		List<SentryStackFrame> frames = new ArrayList<>();
		if (stack == null) {
			return frames;
		}
		for (String line : stack.split("\\R")) {
			Matcher m = frames.size() < MAX_FRAMES && line.length() <= 1500 ? FRAME.matcher(line) : null;
			if (m != null && m.matches()) {
				SentryStackFrame frame = new SentryStackFrame();
				frame.setFunction(PersonalData.mask(m.group(1) != null ? m.group(1) : m.group(2)));
				frame.setFilename(PersonalData.mask(m.group(3)));
				frame.setLineno(Integer.parseInt(m.group(4)));
				frame.setColno(Integer.parseInt(m.group(5)));
				frame.setInApp(true);
				frames.addFirst(frame);
			}
		}
		return frames;
	}
}
