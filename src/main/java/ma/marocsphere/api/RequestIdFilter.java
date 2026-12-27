package ma.marocsphere.api;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.DisconnectedClientHelper;

/**
 * Gives every request an id, before anything else runs (including security).
 *
 * <ul>
 *   <li>Reuses the caller's {@code X-Request-Id} if it is a sane value (a proxy may have set one),
 *       otherwise generates a UUID.</li>
 *   <li>Sends it back in the {@code X-Request-Id} response header.</li>
 *   <li>Puts it in the logging context (MDC key {@code requestId}) and on the request, where the
 *       error envelope reads it.</li>
 * </ul>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(RequestIdFilter.class);

	public static final String HEADER = "X-Request-Id";
	public static final String ATTRIBUTE = RequestIdFilter.class.getName() + ".requestId";
	private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

	/** The id of the given request, or {@code "unknown"} if the filter did not run. */
	public static String current(HttpServletRequest request) {
		Object id = request.getAttribute(ATTRIBUTE);
		return id instanceof String s ? s : "unknown";
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String incoming = request.getHeader(HEADER);
		String id = incoming != null && SAFE.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
		request.setAttribute(ATTRIBUTE, id);
		response.setHeader(HEADER, id);
		MDC.put("requestId", id);
		try {
			chain.doFilter(request, response);
		}
		catch (Exception ex) {
			// Thrown before any controller (security reads the database). Logged here, while the id is known:
			// the server itself would log it after this filter, without it.
			if (response.isCommitted() || DisconnectedClientHelper.isClientDisconnectedException(ex)) {
				throw ex;
			}
			log.error("Unexpected error before a controller, on {} {}", request.getMethod(), request.getRequestURI(), ex);
			response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		}
		finally {
			MDC.remove("requestId");
		}
	}
}
