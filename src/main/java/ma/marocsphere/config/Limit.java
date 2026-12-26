package ma.marocsphere.config;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.boot.convert.DurationStyle;

/** So many calls in so much time, written {@code 30/10m} in the settings (D-82). */
public record Limit(int calls, Duration per) {

	private static final Pattern FORMAT = Pattern.compile("([1-9]\\d{0,6})/([1-9]\\d{0,6}[smhd])");

	/** How Spring reads the setting (the name is its convention); empty is "not set". */
	public static Limit valueOf(String text) {
		if (text.isBlank()) {
			return null;
		}
		Matcher m = FORMAT.matcher(text.trim());
		if (!m.matches()) {
			throw new IllegalArgumentException("a limit is written as calls/time, such as 30/10m or 300/1m");
		}
		return new Limit(Integer.parseInt(m.group(1)), DurationStyle.SIMPLE.parse(m.group(2)));
	}
}
