package ma.marocsphere.core.monitoring;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hides what could name a person, or open a door, in a text that leaves for the error service (D-85):
 * emails, internet addresses, long numbers (phones, RIBs, cards), tokens and keys, what follows
 * {@code ?} or {@code #} in an address, and the value MongoDB quotes for a duplicate. A name inside a sentence cannot
 * be recognised: no error message of ours may hold one.
 */
public final class PersonalData {

	// The text may come from anyone: every repetition is bounded, or cannot be split two ways.
	private static final Pattern DUPLICATE = Pattern.compile("dup key: \\{[^}]*+}?+");
	private static final Pattern AFTER_ADDRESS = Pattern.compile("(/[\\w.%~:-]*+)[?#][^\\s\"'<>]++");
	private static final Pattern EMAIL = Pattern
		.compile("[^\\s@<>\"'(),;:=/]{1,64}@[^\\s@<>\"'(),;:=/]{1,190}\\.\\p{L}{2,24}");
	private static final Pattern LONG_WORD = Pattern.compile("[\\w-]{40,}+");
	private static final Pattern KEY = Pattern.compile("\\b(?:sk|rk|pk|whsec)_\\w++");
	private static final Pattern IPV4 = Pattern.compile("(?<![\\w.])\\d{1,3}(?:\\.\\d{1,3}){3}(?!\\.?\\w)");
	private static final Pattern IPV6 = Pattern.compile("(?<![\\w:])(?=[:a-fA-F]{0,39}\\d)"
			+ "(?:(?:[0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}"
			+ "|(?:[0-9a-fA-F]{1,4}(?::[0-9a-fA-F]{1,4}){0,6})?::(?:[0-9a-fA-F]{1,4}(?::[0-9a-fA-F]{1,4}){0,6})?)(?![\\w:])");
	private static final Pattern IBAN = Pattern.compile("\\b[A-Z]{2}\\d{2}(?: ?[A-Z0-9]{4}){3,7}(?: ?[A-Z0-9]{1,3})?\\b");
	private static final Pattern NUMBER = Pattern
		.compile("(?<!\\w)(?!(?:19|20)\\d{2}-\\d{2}-\\d{2}(?!-?\\d))\\+?\\d(?:[ .-]?\\d){7,40}(?!\\w)");

	private PersonalData() {
	}

	public static String mask(String text) {
		if (text == null || text.isEmpty()) {
			return text;
		}
		String s = DUPLICATE.matcher(text).replaceAll("dup key: {[hidden]}");
		s = AFTER_ADDRESS.matcher(s).replaceAll("$1");
		s = EMAIL.matcher(s).replaceAll("[email]");
		s = KEY.matcher(s).replaceAll("[key]");
		s = IPV6.matcher(IPV4.matcher(s).replaceAll("[address]")).replaceAll("[address]");
		s = IBAN.matcher(s).replaceAll("[number]");
		s = LONG_WORD.matcher(s)
			.replaceAll(m -> m.group().chars().anyMatch(Character::isDigit) ? "[token]" : Matcher.quoteReplacement(m.group()));
		return NUMBER.matcher(s).replaceAll("[number]");
	}
}
