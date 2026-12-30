package ma.marocsphere.core.ratelimit;

import static java.util.Map.entry;

import java.security.Principal;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * The limited routes (launch plan P1.10, D-82), all in one place: a new one is a line here. A call is
 * counted before the controller checks it, so one refused for its content counts too. {@code NEW_CONVERSATION} and
 * {@code SUPPORT_REQUEST} are not here: their routes also find an existing conversation, which is free,
 * so the messaging services count them. {@code PASSWORD_RESET_PER_EMAIL} neither: its service knows the email.
 */
@Configuration
public class RouteLimits implements WebMvcConfigurer {

	/** Method and path exactly as the controllers declare them ({@code everyLimitedRouteExists}). */
	static final Map<String, LimitedAction> ROUTES = Map.ofEntries(
			entry("POST /api/auth/login", LimitedAction.LOGIN),
			entry("POST /api/auth/register", LimitedAction.SIGN_UP),
			entry("PUT /api/account/password", LimitedAction.PASSWORD_CHANGE),
			entry("POST /api/auth/password-reset", LimitedAction.PASSWORD_RESET),
			entry("POST /api/auth/password-reset/confirm", LimitedAction.PASSWORD_RESET_CONFIRM),
			entry("POST /api/auth/email-verification/confirm", LimitedAction.EMAIL_CONFIRM),
			entry("POST /api/account/email-verification", LimitedAction.EMAIL_LINK),
			entry("POST /api/account/email", LimitedAction.EMAIL_CHANGE),
			entry("POST /api/account/email/confirm", LimitedAction.EMAIL_CONFIRM),

			entry("GET /api/public/products", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/experiences", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/experiences/filters", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/artisans", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/artisans/filters", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/artisans/{id}/products", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/artisans/{id}/reviews", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/guides", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/guides/filters", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/guides/{id}/experiences", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/guides/{id}/reviews", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/platform-reviews", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/cooperatives", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/cooperatives/search", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/cooperatives/{id}/products", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/landmarks", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/landmarks/map", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/landmarks/zones", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/offerings/{type}/{id}/slots", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/itineraries/{token}", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/sitemap/{type}", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/community/posts", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/community/groups", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/community/trips", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/departures", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/passports", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/network/codes/{code}", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/network/me", LimitedAction.PUBLIC_SEARCH),
			entry("GET /api/public/network/departures", LimitedAction.PUBLIC_SEARCH),
			entry("POST /api/public/network/departures/{id}/reports", LimitedAction.ERROR_REPORT),
			entry("POST /api/public/network/applications", LimitedAction.SIGN_UP),

			entry("POST /api/public/email-preferences/stop", LimitedAction.EMAIL_STOP),

			entry("POST /api/public/error-reports", LimitedAction.ERROR_REPORT),

			entry("POST /api/client/conversations/{id}/messages", LimitedAction.MESSAGE),
			entry("POST /api/artisan/conversations/{id}/messages", LimitedAction.MESSAGE),
			entry("POST /api/guide/conversations/{id}/messages", LimitedAction.MESSAGE),
			entry("POST /api/account/support/conversations/{id}/messages", LimitedAction.MESSAGE),

			entry("POST /api/client/assistant/chat", LimitedAction.ASSISTANT),

			entry("POST /api/client/reviews", LimitedAction.REVIEW),
			entry("POST /api/account/platform-review", LimitedAction.REVIEW),

			entry("POST /api/account/reports", LimitedAction.REPORT),

			entry("POST /api/artisan/products/{id}/images", LimitedAction.UPLOAD),
			entry("PUT /api/artisan/products/{id}/images/{imageId}", LimitedAction.UPLOAD),
			entry("POST /api/guide/experiences/{id}/images", LimitedAction.UPLOAD),
			entry("PUT /api/guide/experiences/{id}/images/{imageId}", LimitedAction.UPLOAD),
			entry("POST /api/client/community/posts/{id}/images", LimitedAction.UPLOAD),

			entry("POST /api/client/community/posts", LimitedAction.POST),
			entry("PUT /api/client/community/posts/{id}/like", LimitedAction.COMMUNITY),
			entry("DELETE /api/client/community/posts/{id}/like", LimitedAction.COMMUNITY),
			entry("PUT /api/client/community/groups/{id}/membership", LimitedAction.COMMUNITY),
			entry("DELETE /api/client/community/groups/{id}/membership", LimitedAction.COMMUNITY),
			entry("POST /api/client/community/blocks", LimitedAction.COMMUNITY),

			entry("POST /api/client/community/trips", LimitedAction.POST),
			entry("POST /api/client/community/trips/{id}/messages", LimitedAction.MESSAGE),
			entry("POST /api/client/community/trips/{id}/requests", LimitedAction.COMMUNITY),
			entry("POST /api/client/community/trips/{id}/proposals", LimitedAction.COMMUNITY),
			entry("PUT /api/client/community/trips/{id}/proposals/{proposalId}/vote", LimitedAction.COMMUNITY),
			entry("DELETE /api/client/community/trips/{id}/proposals/{proposalId}/vote", LimitedAction.COMMUNITY),

			entry("POST /api/client/departures/{id}/seat", LimitedAction.COMMUNITY),
			entry("POST /api/guide/departures", LimitedAction.POST));

	private final RateLimiter limiter;

	public RouteLimits(RateLimiter limiter) {
		this.limiter = limiter;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new HandlerInterceptor() {
			@Override
			public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
				count(request);
				return true;
			}
		}).addPathPatterns("/api/**");
	}

	private void count(HttpServletRequest request) {
		// Spring answers HEAD with the GET route.
		String method = "HEAD".equals(request.getMethod()) ? "GET" : request.getMethod();
		LimitedAction action = ROUTES
			.get(method + " " + request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
		if (action == null) {
			return;
		}
		if (action.perAddress()) {
			ClientAddress.of(request).ifPresent(address -> limiter.count(action, address));
			return;
		}
		// Security refused anonymous callers before; the principal's name is the account's id.
		Principal account = request.getUserPrincipal();
		if (account != null) {
			limiter.count(action, account.getName());
		}
	}
}
