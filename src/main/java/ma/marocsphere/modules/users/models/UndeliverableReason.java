package ma.marocsphere.modules.users.models;

/** Why an account's address gets no mail (launch plan P1.1, D-79). Never rename one: admin-dash translates it. */
public enum UndeliverableReason {

	/** The mail server answered, while the mail was being sent, that the address does not exist. */
	ADDRESS_REFUSED
}
