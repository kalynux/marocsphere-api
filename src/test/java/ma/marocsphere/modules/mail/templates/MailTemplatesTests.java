package ma.marocsphere.modules.mail.templates;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Properties;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.config.EmailProperties;
import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailLanguage;
import ma.marocsphere.modules.mail.models.MailTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** The words and the layout of the mails (D-79). */
class MailTemplatesTests {

	static final AppLinksProperties LINKS = new AppLinksProperties("https://www.example.test",
			"https://partner.example.test", "https://admin.example.test");

	static MailRenderer renderer(String company, String address) {
		return new MailRenderer(new EmailProperties(EmailProperties.Provider.FAKE, "hello@example.test", "MarocSphere",
				null, List.of(), company, address, new EmailProperties.Smtp(null, 587, EmailProperties.Security.STARTTLS,
						null, null, Duration.ofSeconds(2), Duration.ofSeconds(2))),
				LINKS);
	}

	static final MailRenderer RENDERER = renderer("Example Company Ltd", "1 Example Street");

	static MailRecipient to(String firstName, MailLanguage language) {
		return new MailRecipient(null, "someone@example.test", firstName, language);
	}

	static final NewMail TEST = NewMail.of("test:1", MailTemplate.TEST, "https://www.example.test/a?b=1&c=2");

	@Test
	void theThreeLanguagesSayTheSameThings() {
		Properties fr = RENDERER.words(MailLanguage.FR);
		for (MailLanguage language : MailLanguage.values()) {
			Properties words = RENDERER.words(language);
			assertThat(words.stringPropertyNames()).as(language.tag()).isEqualTo(fr.stringPropertyNames());
			for (MailTemplate t : MailTemplate.values()) {
				assertThat(words.stringPropertyNames()).as(t + " in " + language.tag())
					.contains(t.key() + ".subject", t.key() + ".title", t.key() + ".body");
			}
			words.stringPropertyNames().forEach(key -> {
				assertThat(words.getProperty(key)).as(language.tag() + " " + key).isNotBlank().doesNotContain("'");
				assertThat(slots(words.getProperty(key))).as(language.tag() + " " + key)
					.isEqualTo(slots(fr.getProperty(key)));
			});
		}
	}

	private static List<String> slots(String words) {
		return java.util.regex.Pattern.compile("\\{\\d+}").matcher(words).results().map(r -> r.group()).distinct()
			.sorted().toList();
	}

	@ParameterizedTest
	@CsvSource({ "FR,ltr,Bonjour Amina", "EN,ltr,Hello Amina", "AR,rtl,مرحباً ⁨Amina⁩" })
	void aMailIsInTheRecipientsLanguage(MailLanguage language, String direction, String greeting) {
		RenderedMail mail = RENDERER.render(to("Amina", language), TEST);
		assertThat(mail.html()).contains("<html lang=\"" + language.tag() + "\" dir=\"" + direction + "\">")
			.contains(greeting).contains("Example Company Ltd<br>1 Example Street")
			.contains("href=\"https://www.example.test/a?b=1&amp;c=2\"").doesNotContain("{{");
		assertThat(mail.text()).contains(greeting).contains("Example Company Ltd\n1 Example Street")
			.contains("https://www.example.test/a?b=1&c=2").doesNotContain("<").doesNotContain("{{");
		assertThat(mail.subject()).isNotBlank().doesNotContain("\n");
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = { "fr,FR", "en,EN", "en-GB,EN", "ar-MA,AR", "AR,AR", "de,FR", "null,FR" })
	void anyOtherLanguageGetsFrench(String preferred, MailLanguage expected) {
		assertThat(MailLanguage.of(preferred)).isEqualTo(expected);
	}

	@ParameterizedTest
	@EnumSource(MailLanguage.class)
	void aNameCannotAddHtmlOrFillASlot(MailLanguage language) {
		String html = RENDERER.render(to("<img src=x>{{company}}{0}", language), TEST).html();
		assertThat(html).contains("&lt;img src=x&gt;{{company}}{0}").doesNotContain("<img src=x>");
	}

	@Test
	void theUnsubscribeLinkIsThereOnlyWhenAsked() {
		assertThat(RENDERER.render(to(null, MailLanguage.EN), TEST).html()).contains("Hello,")
			.doesNotContain("Stop receiving");
		RenderedMail mail = RENDERER.render(to(null, MailLanguage.EN), TEST.unsubscribeAt("https://www.example.test/stop"));
		assertThat(mail.html()).contains("href=\"https://www.example.test/stop\"").contains("Stop receiving");
		assertThat(mail.text()).contains("https://www.example.test/stop");
	}

	@ParameterizedTest
	@EnumSource(MailTemplate.class)
	void everyMailFillsAllItsSlotsInEveryLanguage(MailTemplate template) {
		String[] values = { "V0", "V1", "V2", "V3", "V4", "V5" };
		for (MailLanguage language : MailLanguage.values()) {
			RenderedMail mail = RENDERER.render(to("Amina", language),
					NewMail.of("e:1", template, "https://www.example.test", values));
			assertThat(mail.subject() + mail.text()).as(template + " in " + language.tag()).doesNotContain("{", "}");
			assertThat(RENDERER.words(language)).as(template + " in " + language.tag()).containsKey(template.key() + ".button");
		}
	}

	@Test
	void aParagraphWithNothingToSayIsLeftOut() {
		NewMail noReason = NewMail.of("e:1", MailTemplate.ORDER_CANCELLED_ARTISAN, "https://www.example.test", "MS-O-1",
				"by the client", "");
		for (MailLanguage language : MailLanguage.values()) {
			RenderedMail mail = RENDERER.render(to("Amina", language), noReason);
			assertThat(mail.text()).as(language.tag()).doesNotContain("\n\n\n");
			assertThat(mail.html().split("<p style=\"margin:0 0 16px\">")).as(language.tag()).hasSize(4);
		}
	}

	@Test
	void anArabicMailKeepsTheDirectionOfEachLineOfAValue() {
		String lines = "2 × Tajine\n1 × Bag";
		String text = RENDERER.render(to(null, MailLanguage.AR),
				NewMail.of("e:1", MailTemplate.ORDER_TO_SHIP, "https://www.example.test", "MS-O-1", lines, "x"))
			.text();
		assertThat(text).contains("\u20682 × Tajine\u2069\n\u20681 × Bag\u2069");
	}

	@Test
	void aPhraseIsInTheLanguageAskedFor() {
		assertThat(RENDERER.phrase(MailLanguage.EN, "line", "2", "Tajine", "700.00 MAD")).isEqualTo("2 × Tajine: 700.00 MAD");
		assertThat(RENDERER.phrase(MailLanguage.EN, "by.CLIENT")).isEqualTo("by the client");
		assertThat(RENDERER.phrase(MailLanguage.FR, "by.CLIENT")).isNotEqualTo("by the client");
	}

	@Test
	void theBrandSignsWhileTheCompanyIsNotSet() {
		assertThat(renderer("", null).render(to(null, MailLanguage.FR), TEST).text()).contains("\nMarocSphere\n");
	}
}
