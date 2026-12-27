package ma.marocsphere.modules.notifications.services;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import ma.marocsphere.modules.mail.models.MailLanguage;

/** Dates and amounts as they are written in each language of the mails. */
final class MailFormats {

	static final ZoneId MOROCCO = ZoneId.of("Africa/Casablanca");

	private static final DateTimeFormatter FR = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRENCH);

	private static final DateTimeFormatter EN = DateTimeFormatter.ofPattern("d MMMM yyyy 'at' HH:mm", Locale.ENGLISH);

	/** The month names used in Morocco, and the digits used there (1, 2, 3). */
	private static final DateTimeFormatter AR = DateTimeFormatter.ofPattern("d MMMM yyyy، HH:mm",
			Locale.forLanguageTag("ar-MA"));

	private MailFormats() {
	}

	static String date(Instant at, ZoneId zone, MailLanguage language) {
		DateTimeFormatter format = switch (language) {
			case FR -> FR;
			case EN -> EN;
			case AR -> AR;
		};
		return format.format(at.atZone(zone));
	}

	/** 123456 centimes: "1 234,56 MAD" in French, "1,234.56 MAD" in English, "1.234,56 MAD" in Arabic. */
	static String money(long centimes, String currency, MailLanguage language) {
		DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
		symbols.setGroupingSeparator(switch (language) {
			case FR -> '\u00a0';
			case EN -> ',';
			case AR -> '.';
		});
		symbols.setDecimalSeparator(language == MailLanguage.EN ? '.' : ',');
		// The space before the currency does not break: an amount stays on one line.
		return new DecimalFormat("#,##0.00", symbols).format(BigDecimal.valueOf(centimes, 2)) + "\u00a0"
				+ (currency == null ? "MAD" : currency);
	}
}
