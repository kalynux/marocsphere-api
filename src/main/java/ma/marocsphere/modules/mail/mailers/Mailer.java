package ma.marocsphere.modules.mail.mailers;

/**
 * What carries the mails out (D-79), chosen by {@code EMAIL_PROVIDER}. Only {@code MailSender}
 * calls it: every other module writes to the outbox with {@code MailService}.
 */
public interface Mailer {

	/**
	 * Returns once the mail server has accepted the mail.
	 *
	 * @throws MailFailure when it did not
	 */
	void send(OutgoingMail mail) throws MailFailure;
}
