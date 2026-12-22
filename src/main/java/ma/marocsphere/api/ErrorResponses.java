package ma.marocsphere.api;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.core.errors.ApiError;
import ma.marocsphere.core.errors.ErrorCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Builds the error envelope. One place, so the shape cannot drift between the exception
 * handler (errors inside controllers) and the security handlers (errors before a controller
 * is reached, written straight to the response).
 */
@Component
public class ErrorResponses {

	private final ObjectMapper json;

	public ErrorResponses(ObjectMapper json) {
		this.json = json;
	}

	public ResponseEntity<ApiError> entity(HttpServletRequest request, ErrorCode code, String message, Object details) {
		return ResponseEntity.status(code.status())
			.contentType(MediaType.APPLICATION_JSON)
			.body(ApiError.of(RequestIdFilter.current(request), code, message, details));
	}

	public ResponseEntity<ApiError> entity(HttpServletRequest request, ErrorCode code) {
		return entity(request, code, code.defaultMessage(), null);
	}

	/** For filters, where there is no controller to return a ResponseEntity from. */
	public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code) throws IOException {
		response.setStatus(code.status().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		json.writeValue(response.getOutputStream(),
				ApiError.of(RequestIdFilter.current(request), code, code.defaultMessage(), null));
	}
}
