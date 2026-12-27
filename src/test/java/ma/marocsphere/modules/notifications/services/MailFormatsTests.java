package ma.marocsphere.modules.notifications.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import ma.marocsphere.modules.mail.models.MailLanguage;
import org.junit.jupiter.api.Test;

/** Dates and amounts as each language writes them (D-78). */
class MailFormatsTests {

	static final Instant AT = Instant.parse("2026-07-05T08:30:00Z");

	@Test
	void anAmountFollowsTheLanguage() {
		assertThat(MailFormats.money(123_456, "MAD", MailLanguage.FR)).isEqualTo("1\u00a0234,56\u00a0MAD");
		assertThat(MailFormats.money(123_456, "MAD", MailLanguage.EN)).isEqualTo("1,234.56\u00a0MAD");
		assertThat(MailFormats.money(123_456, "MAD", MailLanguage.AR)).isEqualTo("1.234,56\u00a0MAD");
		assertThat(MailFormats.money(5, null, MailLanguage.EN)).isEqualTo("0.05\u00a0MAD");
	}

	@Test
	void aDateFollowsTheLanguageAndIsInMoroccoTime() {
		assertThat(MailFormats.date(AT, MailFormats.MOROCCO, MailLanguage.FR)).isEqualTo("5 juillet 2026 à 09:30");
		assertThat(MailFormats.date(AT, MailFormats.MOROCCO, MailLanguage.EN)).isEqualTo("5 July 2026 at 09:30");
		assertThat(MailFormats.date(AT, MailFormats.MOROCCO, MailLanguage.AR)).contains("2026", "09:30", "يوليوز");
	}
}
