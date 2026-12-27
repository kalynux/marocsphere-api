package ma.marocsphere.core.errors;

/** What may be written in the logs of an error whose message may hold an email address or a mail's text (D-79). */
public final class LogSafe {

	private LogSafe() {
	}

	/** Where it happened, without what it says. */
	public static Exception withoutMessage(RuntimeException ex) {
		Exception safe = new Exception(ex.getClass().getName());
		safe.setStackTrace(ex.getStackTrace());
		return safe;
	}
}
