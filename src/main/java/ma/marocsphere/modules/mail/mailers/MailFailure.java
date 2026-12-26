package ma.marocsphere.modules.mail.mailers;

/** A mail that did not leave. The message holds no address and no password: it is logged and stored. */
public class MailFailure extends Exception {

	public enum Kind {
		/** The address does not exist: trying again is useless. */
		ADDRESS_REFUSED,
		/** The server cannot take any mail now (away, sign-in refused, daily limit): the others would fail too. */
		SERVER_UNAVAILABLE,
		/** This mail was refused, and may pass later (a full mailbox, a check that slows us down). */
		TRY_LATER
	}

	private final Kind kind;

	public MailFailure(Kind kind, String message) {
		super(message);
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}
}
