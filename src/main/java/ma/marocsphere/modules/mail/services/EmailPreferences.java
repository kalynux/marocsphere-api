package ma.marocsphere.modules.mail.services;

import java.util.EnumSet;
import java.util.Set;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.mail.dto.EmailPreferencesDtos;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Service;

/**
 * The mails a person switched off (D-78), from their profile or from the link of a mail. Switching a
 * topic off also removes its mails that have not left yet.
 */
@Service
public class EmailPreferences {

	private final UserService users;
	private final MailService mails;
	private final StopLinks links;

	public EmailPreferences(UserService users, MailService mails, StopLinks links) {
		this.users = users;
		this.mails = mails;
		this.links = links;
	}

	public EmailPreferencesDtos.View of(String userId) {
		return EmailPreferencesDtos.View.of(users.requireById(userId));
	}

	public EmailPreferencesDtos.View replace(String userId, EmailPreferencesDtos.Request wanted) {
		Set<EmailTopic> off = EnumSet.noneOf(EmailTopic.class);
		if (!wanted.reviews()) {
			off.add(EmailTopic.REVIEWS);
		}
		if (!wanted.messages()) {
			off.add(EmailTopic.MESSAGES);
		}
		User saved = users.setEmailTopicsOff(userId, off);
		off.forEach(topic -> mails.withdrawTopic(userId, topic));
		return EmailPreferencesDtos.View.of(saved);
	}

	/** One click from a mail, signed in or not. A second click changes nothing. */
	public void stop(EmailTopic topic, String token) {
		String userId = links.read(token, topic)
			.filter(id -> users.addEmailTopicOff(id, topic))
			.orElseThrow(() -> new AppException(ErrorCode.EMAIL_STOP_LINK_INVALID));
		mails.withdrawTopic(userId, topic);
	}
}
