package ma.marocsphere.core.crypto;

/** An encrypted value that cannot be read: its key is missing, or the value was changed or moved. */
public class UnreadableValueException extends RuntimeException {

	public UnreadableValueException(String message) {
		super(message);
	}
}
