package ma.marocsphere.core.errors;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The error envelope — the same shape as wi-mall's error middleware:
 *
 * <pre>
 *   { "success": false, "requestId": "...",
 *     "error": { "code": "VALIDATION_ERROR", "message": "...", "statusCode": 400, "details": {...}? } }
 * </pre>
 *
 * {@code requestId} is also sent back in the {@code X-Request-Id} header and appears in every
 * log line of that request, so a user's error report can be matched to the server logs.
 */
public record ApiError(boolean success, String requestId, Body error) {

	public record Body(String code, String message, int statusCode,
			@JsonInclude(JsonInclude.Include.NON_NULL) Object details) {
	}

	public static ApiError of(String requestId, ErrorCode code, String message, Object details) {
		return new ApiError(false, requestId, new Body(code.name(), message, code.status().value(), details));
	}
}
