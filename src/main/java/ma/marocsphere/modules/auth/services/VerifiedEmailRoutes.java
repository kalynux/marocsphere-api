package ma.marocsphere.modules.auth.services;

import java.security.Principal;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * What an account may not do before its address is confirmed (launch plan P1.4, D-84), all in one place: a new
 * one is a line here. They answer {@code 403 EMAIL_NOT_VERIFIED}. One more is not a route of its own: switching a
 * private tour on, which {@code GuideService} checks.
 */
@Configuration
public class VerifiedEmailRoutes implements WebMvcConfigurer {

	/** Method and path exactly as the controllers declare them ({@code everyRouteExists}). */
	public static final Set<String> ROUTES = Set.of(
			"POST /api/client/checkout",
			"POST /api/client/reservations",
			"POST /api/client/conversations",
			"POST /api/client/conversations/{id}/messages",
			"POST /api/client/community/posts",
			"POST /api/client/community/posts/{id}/publish",
			"POST /api/client/community/trips",
			"POST /api/client/community/trips/{id}/requests",
			"POST /api/client/community/trips/{id}/invitation/accept",
			"POST /api/client/community/trips/{id}/messages",
			"POST /api/client/departures/{id}/seat",
			"POST /api/guide/departures",
			"POST /api/artisan/products/{id}/publish",
			"POST /api/guide/experiences/{id}/publish");

	private final UserService users;

	public VerifiedEmailRoutes(UserService users) {
		this.users = users;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new HandlerInterceptor() {
			@Override
			public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
				// Security refused anonymous callers and other roles before; the principal's name is the account's id.
				Principal account = request.getUserPrincipal();
				if (account != null && ROUTES.contains(request.getMethod() + " "
						+ request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE))) {
					users.requireConfirmedEmail(account.getName());
				}
				return true;
			}
		}).addPathPatterns("/api/**");
	}
}
