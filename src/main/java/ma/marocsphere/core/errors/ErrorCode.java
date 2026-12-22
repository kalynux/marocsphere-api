package ma.marocsphere.core.errors;

import org.springframework.http.HttpStatus;

/**
 * The registry of every error code the API can return — the Java version of wi-mall's
 * {@code ERROR_CODES}. The frontends switch on {@code error.code}, never on the message.
 *
 * <p>Rules:
 * <ul>
 *   <li>A code is {@code DOMAIN_WHAT}: the prefix names the module ({@code AUTH_}, {@code CATALOG_},
 *       {@code ORDER_}, …).</li>
 *   <li>Once a frontend uses a code, never rename it: add a new one instead.</li>
 *   <li>Each module adds its own codes here when it is ported (Step 3).</li>
 * </ul>
 */
public enum ErrorCode {

	// ── Generic ────────────────────────────────────────────────────────────────
	VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Validation failed"),
	REQUEST_MALFORMED(HttpStatus.BAD_REQUEST, "The request body or parameters could not be read"),
	NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "This HTTP method is not allowed here"),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported content type"),
	CONFLICT(HttpStatus.CONFLICT, "The request conflicts with the current state"),
	INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong"),

	// ── Auth ───────────────────────────────────────────────────────────────────
	AUTH_MISSING_TOKEN(HttpStatus.UNAUTHORIZED, "Authentication token required"),
	AUTH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "Invalid token"),
	AUTH_TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Access token expired"),
	AUTH_TOKEN_REVOKED(HttpStatus.UNAUTHORIZED, "This session has ended, please sign in again"),
	AUTH_FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have access to this resource"),
	/** Unknown email or wrong password: deliberately the same answer for both. */
	AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Email or password is incorrect"),
	AUTH_ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "This account is suspended"),
	/** A role with no dashboard yet (DMC, D-18 / D-36). */
	AUTH_ROLE_NO_DASHBOARD(HttpStatus.FORBIDDEN, "This type of account cannot sign in yet"),
	/** Sign-up asked for a role that cannot be self-created (only CLIENT, ARTISAN, GUIDE can). */
	AUTH_ROLE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "This type of account cannot be created by sign-up"),
	AUTH_EMAIL_TAKEN(HttpStatus.CONFLICT, "An account already exists with this email"),

	// ── System ─────────────────────────────────────────────────────────────────
	SYSTEM_NOT_READY(HttpStatus.SERVICE_UNAVAILABLE, "The service is not ready");

	private final HttpStatus status;
	private final String defaultMessage;

	ErrorCode(HttpStatus status, String defaultMessage) {
		this.status = status;
		this.defaultMessage = defaultMessage;
	}

	public HttpStatus status() {
		return status;
	}

	public String defaultMessage() {
		return defaultMessage;
	}
}
