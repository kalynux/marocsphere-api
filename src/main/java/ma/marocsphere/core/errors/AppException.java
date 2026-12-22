package ma.marocsphere.core.errors;

import java.util.Map;

/**
 * The one exception services throw for an expected failure — the Java version of wi-mall's
 * {@code AppError}. {@code GlobalExceptionHandler} turns it into the error envelope with the
 * code's HTTP status.
 *
 * <pre>
 *   throw new AppException(ErrorCode.NOT_FOUND);
 *   throw new AppException(ErrorCode.NOT_FOUND, "Product not found");
 *   throw new AppException(ErrorCode.CONFLICT, "Slot already booked", Map.of("slotId", id));
 * </pre>
 */
public class AppException extends RuntimeException {

	private final ErrorCode code;
	private final transient Map<String, Object> details;

	public AppException(ErrorCode code) {
		this(code, code.defaultMessage(), null);
	}

	public AppException(ErrorCode code, String message) {
		this(code, message, null);
	}

	public AppException(ErrorCode code, String message, Map<String, Object> details) {
		super(message);
		this.code = code;
		this.details = details;
	}

	public ErrorCode code() {
		return code;
	}

	public Map<String, Object> details() {
		return details;
	}
}
