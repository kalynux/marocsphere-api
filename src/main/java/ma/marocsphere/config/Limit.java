package ma.marocsphere.config;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.boot.convert.DurationStyle;

/** So many calls in so much time, written {@code 30/10m} in the settings (D-82). */
public record Limit(int calls, Duration per) {

	/** What a setting says when it is missing or wrong, after its name. */
	static final String EXPECTED = "must be written calls/time, such as 30/10m";

	private static final Pattern FORMAT = Pattern.compile("([1-9]\\d{0,6})/([1-9]\\d{0,6}[smhd])");

	/** How Spring reads the setting (the name is its convention); null, which names the setting, when it is not a limit. */
	public static Limit valueOf(String text) {
		Matcher m = FORMAT.matcher(text.trim());
		if (!m.matches()) {
			return null;
		}
		return new Limit(Integer.parseInt(m.group(1)), DurationStyle.SIMPLE.parse(m.group(2)));
	}
}
