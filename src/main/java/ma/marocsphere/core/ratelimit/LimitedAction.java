package ma.marocsphere.core.ratelimit;

/** What is limited (D-82), and whether it is counted per internet address or per account. */
public enum LimitedAction {

	LOGIN(true),
	SIGN_UP(true),
	/** Asking for a password reset link. */
	PASSWORD_RESET(true),
	/** Choosing the new password with the link. */
	PASSWORD_RESET_CONFIRM(true),
	/** The public lists, searches and booking slots, all together. */
	PUBLIC_SEARCH(true),
	/** The link of a mail that stops a kind of mail. */
	EMAIL_STOP(true),
	/** Messages to artisans, guides, clients and support, all together. */
	MESSAGE(false),
	/** Counted by the service, only when a conversation is really created. */
	NEW_CONVERSATION(false),
	/** Counted by the service, only when a conversation with support is really created. */
	SUPPORT_REQUEST(false),
	REVIEW(false),
	UPLOAD(false),
	PASSWORD_CHANGE(false),
	/** Counted by the service, for one email address, whether an account has it or not. */
	PASSWORD_RESET_EMAIL(false);

	private final boolean perAddress;

	LimitedAction(boolean perAddress) {
		this.perAddress = perAddress;
	}

	public boolean perAddress() {
		return perAddress;
	}
}
