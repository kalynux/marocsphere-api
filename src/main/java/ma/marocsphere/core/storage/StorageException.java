package ma.marocsphere.core.storage;

/** The storage could not be reached or refused the operation. Becomes {@code STORAGE_UNAVAILABLE}. */
public class StorageException extends RuntimeException {

	public StorageException(String message, Throwable cause) {
		super(message, cause);
	}
}
