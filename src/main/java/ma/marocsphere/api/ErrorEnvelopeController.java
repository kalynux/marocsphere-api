package ma.marocsphere.api;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import ma.marocsphere.core.errors.ApiError;
import ma.marocsphere.core.errors.ErrorCode;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Replaces Spring Boot's default {@code /error} page. The servlet container forwards here when
 * an error happens outside a controller (in a filter, for example); without this, those errors
 * would come back in Spring's own JSON shape instead of our envelope.
 */
@RestController
public class ErrorEnvelopeController implements ErrorController {

	private final ErrorResponses errors;

	public ErrorEnvelopeController(ErrorResponses errors) {
		this.errors = errors;
	}

	@RequestMapping("/error")
	ResponseEntity<ApiError> error(HttpServletRequest request) {
		Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		int code = status instanceof Integer i ? i : 500;
		ErrorCode errorCode = switch (code) {
			case 400 -> ErrorCode.REQUEST_MALFORMED;
			case 401 -> ErrorCode.AUTH_MISSING_TOKEN;
			case 403 -> ErrorCode.AUTH_FORBIDDEN;
			case 404 -> ErrorCode.NOT_FOUND;
			case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
			case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
			default -> ErrorCode.INTERNAL_SERVER_ERROR;
		};
		return errors.entity(request, errorCode);
	}
}
