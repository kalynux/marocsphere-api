package ma.marocsphere.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.core.errors.ApiError;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.ratelimit.RateLimitedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import ma.marocsphere.core.storage.StorageException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.util.DisconnectedClientHelper;

/**
 * Turns every exception thrown inside a controller into the error envelope — the Java version
 * of wi-mall's error middleware. Controllers and services never build error responses
 * themselves: they throw {@link AppException}.
 *
 * <p>Unexpected exceptions are logged with their stack trace and answered with a generic
 * message, so internal details never reach the client.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	/** Refused because the owner turned the function off (D-77): nothing failed, so no ERROR line. */
	private static final Set<ErrorCode> TURNED_OFF = Set.of(ErrorCode.ASSISTANT_DISABLED, ErrorCode.PRICING_DISABLED,
			ErrorCode.COMMUNITY_DISABLED);

	private final ErrorResponses errors;

	public GlobalExceptionHandler(ErrorResponses errors) {
		this.errors = errors;
	}

	/** The apps read when to try again in the body; the header says it to everything else. */
	@ExceptionHandler(RateLimitedException.class)
	ResponseEntity<ApiError> rateLimited(RateLimitedException ex, HttpServletRequest request,
			HttpServletResponse response) {
		response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(ex.retryAfterSeconds()));
		return errors.entity(request, ex.code(), ex.getMessage(), ex.details());
	}

	@ExceptionHandler(AppException.class)
	ResponseEntity<ApiError> app(AppException ex, HttpServletRequest request) {
		if (ex.code() == ErrorCode.UPLOAD_BUSY) {
			// Nothing is broken: no alert.
			log.warn("{} on {} {}", ex.code(), request.getMethod(), request.getRequestURI());
		}
		else if (ex.code().status().is5xxServerError() && !TURNED_OFF.contains(ex.code())) {
			log.error("{} on {} {}", ex.code(), request.getMethod(), request.getRequestURI(), ex);
		}
		return errors.entity(request, ex.code(), ex.getMessage(), ex.details());
	}

	/** {@code @Valid} on a request body failed: one entry per invalid field. */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> invalidBody(MethodArgumentNotValidException ex, HttpServletRequest request) {
		Map<String, String> fields = new LinkedHashMap<>();
		for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
			fields.putIfAbsent(fe.getField(), fe.getDefaultMessage());
		}
		return errors.entity(request, ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("fields", fields));
	}

	/** Validation on {@code @RequestParam} / {@code @PathVariable} failed. */
	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ApiError> invalidParams(HandlerMethodValidationException ex, HttpServletRequest request) {
		List<String> problems = ex.getAllErrors().stream().map(e -> e.getDefaultMessage()).toList();
		return errors.entity(request, ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("problems", problems));
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class })
	ResponseEntity<ApiError> malformed(Exception ex, HttpServletRequest request) {
		return errors.entity(request, ErrorCode.REQUEST_MALFORMED);
	}

	/** Over {@code spring.servlet.multipart.max-file-size}: rejected while the upload is read. */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	ResponseEntity<ApiError> tooLarge(MaxUploadSizeExceededException ex, HttpServletRequest request) {
		return errors.entity(request, ErrorCode.UPLOAD_TOO_LARGE);
	}

	/** A route that takes a file, called without one, or with a body that is not multipart. */
	@ExceptionHandler({ MissingServletRequestPartException.class, MultipartException.class })
	ResponseEntity<ApiError> noFile(Exception ex, HttpServletRequest request) {
		return errors.entity(request, ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
				Map.of("fields", Map.of("file", "An image file is required (multipart field file)")));
	}

	@ExceptionHandler(StorageException.class)
	ResponseEntity<ApiError> storage(StorageException ex, HttpServletRequest request) {
		log.error("Storage failure on {} {}", request.getMethod(), request.getRequestURI(), ex);
		return errors.entity(request, ErrorCode.STORAGE_UNAVAILABLE);
	}

	@ExceptionHandler(NoResourceFoundException.class)
	ResponseEntity<ApiError> notFound(NoResourceFoundException ex, HttpServletRequest request) {
		return errors.entity(request, ErrorCode.NOT_FOUND);
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	ResponseEntity<ApiError> method(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
		return errors.entity(request, ErrorCode.METHOD_NOT_ALLOWED);
	}

	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	ResponseEntity<ApiError> mediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
		return errors.entity(request, ErrorCode.UNSUPPORTED_MEDIA_TYPE);
	}

	/**
	 * Thrown by {@code @PreAuthorize} on a controller. Re-thrown on purpose: Spring Security then
	 * answers 401 for an anonymous caller and 403 for a signed-in one, through the same handlers
	 * as the URL rules in {@code SecurityConfig}.
	 */
	@ExceptionHandler({ AccessDeniedException.class, AuthenticationException.class })
	void security(RuntimeException ex) {
		throw ex;
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> unexpected(Exception ex, HttpServletRequest request) {
		// Other Spring MVC exceptions carry their own HTTP status: keep it rather than reporting a 500.
		if (ex instanceof ErrorResponse er && !er.getStatusCode().is5xxServerError()) {
			ErrorCode code = er.getStatusCode().value() == HttpStatus.NOT_FOUND.value() ? ErrorCode.NOT_FOUND
					: ErrorCode.REQUEST_MALFORMED;
			return errors.entity(request, code);
		}
		if (DisconnectedClientHelper.isClientDisconnectedException(ex)) {
			// The visitor left before the end of the answer: nobody to answer, nothing to repair.
			log.debug("client gone on {} {}", request.getMethod(), request.getRequestURI());
			return null;
		}
		log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
		return errors.entity(request, ErrorCode.INTERNAL_SERVER_ERROR);
	}
}
