package ma.marocsphere.modules.mail.models;

/**
 * Every mail MarocSphere sends. Its words are in {@code resources/mail/messages_<language>.properties},
 * under {@link #key()}: {@code .subject}, {@code .title}, {@code .body} (a blank line starts a new
 * paragraph) and, when the mail has a button, {@code .button}. A new one needs them in the three
 * languages ({@code MailTemplatesTests}).
 */
public enum MailTemplate {

	/** The setup check: {@code java -jar app.jar mail test --to <address>}. */
	TEST("test");

	private final String key;

	MailTemplate(String key) {
		this.key = key;
	}

	public String key() {
		return key;
	}
}
