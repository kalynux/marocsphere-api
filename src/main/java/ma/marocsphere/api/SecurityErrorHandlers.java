package ma.marocsphere.api;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.core.auth.JwtConfig;
import ma.marocsphere.core.errors.ErrorCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * What Spring Security answers when it stops a request before any controller runs — in our
 * error envelope, with a precise code:
 *
 * <ul>
 *   <li>401 {@code AUTH_MISSING_TOKEN}: no token on a route that needs one.</li>
 *   <li>401 {@code AUTH_TOKEN_EXPIRED} / {@code AUTH_TOKEN_REVOKED} / {@code AUTH_TOKEN_INVALID}.</li>
 *   <li>403 {@code AUTH_FORBIDDEN}: valid token, wrong role.</li>
 * </ul>
 */
@Component
public class SecurityErrorHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final ErrorResponses errors;

	public SecurityErrorHandlers(ErrorResponses errors) {
		this.errors = errors;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
			throws IOException {
		errors.write(request, response, codeFor(ex));
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
			throws IOException {
		errors.write(request, response, ErrorCode.AUTH_FORBIDDEN);
	}

	static ErrorCode codeFor(AuthenticationException ex) {
		if (!(ex instanceof InvalidBearerTokenException)) {
			return ErrorCode.AUTH_MISSING_TOKEN;
		}
		String message = ex.getMessage() == null ? "" : ex.getMessage();
		if (message.contains(JwtConfig.REVOKED_DESCRIPTION)) {
			return ErrorCode.AUTH_TOKEN_REVOKED;
		}
		if (message.contains("expired")) {
			return ErrorCode.AUTH_TOKEN_EXPIRED;
		}
		return ErrorCode.AUTH_TOKEN_INVALID;
	}
}
