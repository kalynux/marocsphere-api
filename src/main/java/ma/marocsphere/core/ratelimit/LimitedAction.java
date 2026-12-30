package ma.marocsphere.core.ratelimit;

/** What is limited (D-82), and whether it is counted per internet address; else per account, or as its comment says. */
public enum LimitedAction {

	LOGIN(true),
	/** Opening an account, or asking to work with MarocSphere. */
	SIGN_UP(true),
	/** Asking for password reset links, whatever the email. */
	PASSWORD_RESET(true),
	/** Choosing the new password with the link. */
	PASSWORD_RESET_CONFIRM(true),
	/** Opening the link that confirms an address, or the one that changes it. */
	EMAIL_CONFIRM(true),
	/** The public lists, searches and booking slots, all together. */
	PUBLIC_SEARCH(true),
	/** The link of a mail that stops a kind of mail. */
	EMAIL_STOP(true),
	/** The errors the apps report. */
	ERROR_REPORT(true),
	/** Counted by the controller, for everybody together: one problem on a busy page must not flood the error service. */
	ERROR_REPORT_TOTAL(false),
	/** Messages to artisans, guides, clients and support, all together. */
	MESSAGE(false),
	/** Messages to the AI assistant: each one is work for the model, or a cost (D-203). */
	ASSISTANT(false),
	/** Counted by the service, for one account: what one client may cost in a day (D-209). */
	ASSISTANT_DAY(false),
	/** Counted by the service, for everybody together: what the model may cost in a day, whatever the number of accounts. */
	ASSISTANT_TOTAL(false),
	/** Counted by the service, only when a conversation is really created. */
	NEW_CONVERSATION(false),
	/** Counted by the service, only when a conversation with support is really created. */
	SUPPORT_REQUEST(false),
	REVIEW(false),
	/** Reporting an item to MarocSphere. Not {@link #ERROR_REPORT}. */
	REPORT(false),
	UPLOAD(false),
	/** Starting a post (D-103). */
	POST(false),
	/** Likes, joining and leaving groups, blocking: all together (D-103). */
	COMMUNITY(false),
	PASSWORD_CHANGE(false),
	/** Asking for the link that confirms an address again. */
	EMAIL_LINK(false),
	/** Asking to change the address, a wrong password included. */
	EMAIL_CHANGE(false),
	/** Counted by the service, for one email address, whether an account has it or not. */
	PASSWORD_RESET_PER_EMAIL(false);

	private final boolean perAddress;

	LimitedAction(boolean perAddress) {
		this.perAddress = perAddress;
	}

	public boolean perAddress() {
		return perAddress;
	}
}
