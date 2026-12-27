package ma.marocsphere.core.monitoring;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.sentry.Sentry;
import io.sentry.SentryEvent;
import io.sentry.SentryLevel;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.SentryStackFrame;
import io.sentry.protocol.SentryStackTrace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Passes the errors of the apps on to the error service (launch plan P1.13, D-85), so that it never sees a visitor's
 * internet address. Each is also a line of the log, for when the error service is away.
 */
@Service
public class AppErrors {

	private static final Logger log = LoggerFactory.getLogger(AppErrors.class);

	/** {@code at name (address:line:column)} (Chrome, Edge, Node) or {@code name@address:line:column} (Firefox, Safari). */
	private static final Pattern FRAME = Pattern
		.compile("^\\s*(?:at (?:(.{1,300}?) \\()?|([^@]{0,300})@)(\\S{1,1000}?):(\\d{1,9}):(\\d{1,9})\\)?\\s*$");

	private static final int MAX_FRAMES = 50;

	/** Anyone may send a report, and each new problem is a mail: past this many in a day, the new ones are one. */
	static final int PROBLEMS_A_DAY = 20;

	/** Ids and numbers: they change from one record to the next. */
	private static final Pattern RECORD = Pattern.compile("[0-9a-fA-F-]{8,}+|\\d++");

	private final Clock clock;
	private final Set<List<String>> known = new HashSet<>();
	private LocalDate day;

	public AppErrors(Clock clock) {
		this.clock = clock;
	}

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
		event.setFingerprints(problem(report, frames));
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
		log.warn("an error of the app {}: {}: {} (page {}, request {}, release {})", report.app(), forLog(report.name()),
				forLog(report.message()), forLog(event.getTransaction()), report.requestId(), report.release());
		Sentry.captureEvent(event);
	}

	/** What counts as one problem: the same error in the same file of the same app, whatever the page or the record. */
	synchronized List<String> problem(AppErrorReport report, List<SentryStackFrame> frames) {
		LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
		if (!today.equals(day)) {
			day = today;
			known.clear();
		}
		String message = report.message() == null ? "" : PersonalData.mask(report.message());
		List<String> problem = List.of(report.app().name(), PersonalData.mask(report.name()),
				RECORD.matcher(message).replaceAll("#"), frames.isEmpty() ? "" : frames.getLast().getFilename());
		if (known.contains(problem) || known.size() < PROBLEMS_A_DAY) {
			known.add(problem);
			return problem;
		}
		return List.of("apps", "more new errors than a day may bring", today.toString());
	}

	/** On one line: the text comes from anyone, and could imitate a line of the log. */
	private static String forLog(String text) {
		String s = text == null ? "" : PersonalData.mask(text).replaceAll("[\\p{Cntrl}\\u2028\\u2029]+", " ");
		return s.length() <= 300 ? s : s.substring(0, 300) + "…";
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
