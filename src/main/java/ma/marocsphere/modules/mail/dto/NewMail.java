package ma.marocsphere.modules.mail.dto;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.mail.models.MailTemplate;

/**
 * A mail to write to the outbox.
 *
 * @param eventKey what happened and to what, made of ids only ({@code order-shipped:<order id>}):
 * the same key sends one mail per recipient, however often the event is told
 * @param values the {@code {0}}, {@code {1}}… of the template's words, shown as they are
 * @param buttonUrl where the template's button leads; null when it has none
 * @param unsubscribeUrl where the person can stop this kind of mail; null for a mail nobody can switch off
 * @param expiresAt past it the mail is useless and is not sent; null when it always is useful
 */
public record NewMail(String eventKey, MailTemplate template, List<String> values, String buttonUrl,
		String unsubscribeUrl, Instant expiresAt) {

	public static NewMail of(String eventKey, MailTemplate template, String buttonUrl, String... values) {
		return new NewMail(eventKey, template, List.of(values), buttonUrl, null, null);
	}

	public NewMail expiringAt(Instant at) {
		return new NewMail(eventKey, template, values, buttonUrl, unsubscribeUrl, at);
	}

	public NewMail unsubscribeAt(String url) {
		return new NewMail(eventKey, template, values, buttonUrl, url, expiresAt);
	}
}
