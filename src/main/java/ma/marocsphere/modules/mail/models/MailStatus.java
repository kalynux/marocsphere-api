package ma.marocsphere.modules.mail.models;

/** Where a mail of the outbox stands (D-79). Every status but {@link #PENDING} is final. */
public enum MailStatus {

	/** To send, now or at its next attempt. */
	PENDING,
	/** Accepted by the mail server. */
	SENT,
	/** Given up: refused, or a day of attempts without success. */
	FAILED,
	/** Not sent in time to be of use (a link that no longer works). */
	EXPIRED,
	/** Not sent: the account's address is marked undeliverable. */
	SUPPRESSED,
	/** Not sent: the address is not on {@code EMAIL_ALLOW_LIST}. Its text is kept, to be read. */
	HELD
}
