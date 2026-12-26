package ma.marocsphere.modules.mail.models;

import java.util.Locale;

/** The languages of the mails. */
public enum MailLanguage {

	FR(false), EN(false), AR(true);

	private final boolean rightToLeft;

	MailLanguage(boolean rightToLeft) {
		this.rightToLeft = rightToLeft;
	}

	public boolean rightToLeft() {
		return rightToLeft;
	}

	/** {@code fr}, {@code en}, {@code ar}. */
	public String tag() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** The language of an account's {@code preferredLanguage} ({@code en}, {@code en-GB}); French for any other. */
	public static MailLanguage of(String preferredLanguage) {
		if (preferredLanguage != null) {
			String language = preferredLanguage.trim().toLowerCase(Locale.ROOT).split("[-_]", 2)[0];
			for (MailLanguage l : values()) {
				if (l.tag().equals(language)) {
					return l;
				}
			}
		}
		return FR;
	}
}
