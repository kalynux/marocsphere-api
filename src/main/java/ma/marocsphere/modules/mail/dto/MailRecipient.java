package ma.marocsphere.modules.mail.dto;

import ma.marocsphere.modules.mail.models.MailLanguage;
import ma.marocsphere.modules.users.models.User;

/**
 * Who a mail goes to.
 *
 * @param userId the account, null when the address belongs to none (a test). Give it whenever there is
 * one, even for an address the account does not have yet: closing the account deletes its mails by it
 * @param firstName for the greeting, may be null
 */
public record MailRecipient(String userId, String address, String firstName, MailLanguage language) {

	public static MailRecipient of(User user) {
		return new MailRecipient(user.getId(), user.getEmail(), user.getFirstName(),
				MailLanguage.of(user.getPreferredLanguage()));
	}

	/** An address without an account. */
	public static MailRecipient address(String address, MailLanguage language) {
		return new MailRecipient(null, User.normaliseEmail(address), null, language);
	}
}
