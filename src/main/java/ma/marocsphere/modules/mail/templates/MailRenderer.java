package ma.marocsphere.modules.mail.templates;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.config.EmailProperties;
import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailLanguage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Writes a mail in the recipient's language (D-79): the words of
 * {@code resources/mail/messages_<language>.properties} in the one layout,
 * {@code resources/mail/layout.html}, and the same words as plain text. A paragraph whose only words are an
 * empty value is left out. Everything put in the
 * layout is escaped, so a name can never add HTML to a mail.
 */
@Component
public class MailRenderer {

	private static final Pattern SLOT = Pattern.compile("\\{\\{(\\w+)}}");

	private final EmailProperties email;
	private final AppLinksProperties links;
	private final String layout;
	private final Map<MailLanguage, Properties> words = new EnumMap<>(MailLanguage.class);

	public MailRenderer(EmailProperties email, AppLinksProperties links) {
		this.email = email;
		this.links = links;
		this.layout = read("mail/layout.html");
		for (MailLanguage language : MailLanguage.values()) {
			words.put(language, load("mail/messages_" + language.tag() + ".properties"));
		}
	}

	/** A mail in one language, before it is laid out. {@code button} is null when there is none. */
	private record Words(String subject, String title, String greeting, List<String> paragraphs, String button) {
	}

	public RenderedMail render(MailRecipient to, NewMail mail) {
		MailLanguage language = to.language();
		String key = mail.template().key();
		Object[] values = mail.values().stream().map(v -> isolated(language, v)).toArray();
		String subject = say(language, key + ".subject", mail.values().toArray()).replaceAll("\\s+", " ").trim();
		String greeting = to.firstName() == null || to.firstName().isBlank() ? say(language, "layout.greeting")
				: say(language, "layout.greeting.name", isolated(language, to.firstName().trim()));
		Words words = new Words(subject, say(language, key + ".title", values), greeting,
				Arrays.stream(say(language, key + ".body", values).split("\n\n")).filter(p -> !p.isBlank()).toList(),
				mail.buttonUrl() == null ? null : say(language, key + ".button", values));
		return new RenderedMail(subject, html(language, words, mail), text(language, words, mail));
	}

	/**
	 * In a right-to-left mail, a value keeps its own direction (Unicode "first strong isolate"): without it,
	 * a Latin name or an amount moves the punctuation and the numbers around it.
	 */
	private static String isolated(MailLanguage language, String value) {
		if (!language.rightToLeft()) {
			return value;
		}
		// Line by line: the direction of a value never goes past the end of a paragraph.
		return value.lines().map(line -> line.isBlank() ? line : "\u2068" + line + "\u2069")
			.collect(Collectors.joining("\n"));
	}

	/**
	 * A part of a mail that depends on the case, in the recipient's language: the words of
	 * {@code phrase.<key>}, to give as one of the mail's values.
	 */
	public String phrase(MailLanguage language, String key, String... values) {
		return say(language, "phrase." + key,
				Arrays.stream(values).map(v -> isolated(language, v)).toArray());
	}

	private String html(MailLanguage language, Words words, NewMail mail) {
		Map<String, String> slots = new HashMap<>();
		slots.put("lang", language.tag());
		slots.put("dir", language.rightToLeft() ? "rtl" : "ltr");
		slots.put("align", language.rightToLeft() ? "right" : "left");
		slots.put("subject", escape(words.subject()));
		slots.put("site", escape(links.site()));
		slots.put("title", escape(words.title()));
		slots.put("greeting", escape(words.greeting()));
		StringBuilder body = new StringBuilder();
		for (String paragraph : words.paragraphs()) {
			body.append("<p style=\"margin:0 0 16px\">").append(escape(paragraph).replace("\n", "<br>")).append("</p>\n");
		}
		slots.put("body", body.toString());
		slots.put("button", words.button() == null ? "" : """
				<p style="margin:24px 0"><a href="%1$s" style="display:inline-block;padding:12px 24px;\
				background:#9a3f1d;color:#ffffff;text-decoration:none;border-radius:6px;font-weight:bold">%2$s</a></p>
				<p style="margin:0 0 16px;font-size:13px;color:#5c5048">%3$s<br>\
				<a href="%1$s" dir="ltr" style="color:#9a3f1d;word-break:break-all">%1$s</a></p>
				""".formatted(escape(mail.buttonUrl()), escape(words.button()), escape(say(language, "layout.linkFallback"))));
		slots.put("reason", escape(say(language, "layout.reason")));
		slots.put("company", escape(company()).replace("\n", "<br>"));
		slots.put("unsubscribe", mail.unsubscribeUrl() == null ? "" : """
				<p style="margin:8px 0 0"><a href="%s" style="color:#5c5048">%s</a></p>
				""".formatted(escape(mail.unsubscribeUrl()), escape(say(language, "layout.unsubscribe"))));
		// One pass: a value that looks like a slot is not filled again.
		return SLOT.matcher(layout).replaceAll(m -> {
			String value = slots.get(m.group(1));
			if (value == null) {
				throw new IllegalStateException("mail/layout.html: unknown slot " + m.group(1));
			}
			return Matcher.quoteReplacement(value);
		});
	}

	private String text(MailLanguage language, Words words, NewMail mail) {
		StringBuilder out = new StringBuilder(words.title()).append("\n\n").append(words.greeting()).append("\n\n")
			.append(String.join("\n\n", words.paragraphs())).append("\n\n");
		if (words.button() != null) {
			out.append(words.button()).append("\n").append(mail.buttonUrl()).append("\n\n");
		}
		out.append("-- \n").append(say(language, "layout.reason")).append("\n").append(company()).append("\n")
			.append(links.site()).append("\n");
		if (mail.unsubscribeUrl() != null) {
			out.append("\n").append(say(language, "layout.unsubscribe")).append("\n").append(mail.unsubscribeUrl())
				.append("\n");
		}
		return out.toString();
	}

	/** The legal footer; the brand alone while the company is not set (refused in production). */
	private String company() {
		return email.hasCompany() ? email.companyName().trim() + "\n" + email.companyAddress().trim() : "MarocSphere";
	}

	private String say(MailLanguage language, String key, Object... values) {
		String pattern = words.get(language).getProperty(key);
		if (pattern == null) {
			throw new IllegalStateException("messages_" + language.tag() + ".properties has no " + key);
		}
		return new MessageFormat(pattern, Locale.ROOT).format(values);
	}

	/** For the test that compares the languages. */
	Properties words(MailLanguage language) {
		return words.get(language);
	}

	private static String escape(String s) {
		return HtmlUtils.htmlEscape(s, StandardCharsets.UTF_8.name());
	}

	private static String read(String path) {
		try (InputStream in = new ClassPathResource(path).getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static Properties load(String path) {
		Properties p = new Properties();
		try (InputStream in = new ClassPathResource(path).getInputStream()) {
			p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return p;
	}
}
