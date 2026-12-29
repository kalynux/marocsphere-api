package ma.marocsphere.modules.users.models;

/**
 * The mails a person can switch off (D-78). Every other mail (money, bookings, orders, listings, the
 * account) is always sent. The codes are in the links of the mails already sent: never rename one.
 */
public enum EmailTopic {

	/** A client reviewed them; a client is invited to review (P2.6). */
	REVIEWS,
	/** Someone wrote to them, or support closed their request. */
	MESSAGES
}
