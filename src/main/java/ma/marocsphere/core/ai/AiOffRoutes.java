package ma.marocsphere.core.ai;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.config.AiProperties;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * With {@code AI_PROVIDER=none} every route of the assistant and of the price predictions says that it is
 * off (launch plan P1.14, D-77), a route added later included. Before the request's content is checked, and
 * after the caller is: security ran before, and the staff permissions are an interceptor of an earlier order.
 */
@Configuration
public class AiOffRoutes implements WebMvcConfigurer {

	/** The other interceptors keep Spring's default order, 0. */
	private static final int AFTER_PERMISSIONS = 1;

	private final AiProperties ai;

	public AiOffRoutes(AiProperties ai) {
		this.ai = ai;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		if (!ai.isOff()) {
			return;
		}
		refuse(registry, "/api/client/assistant/**", ErrorCode.ASSISTANT_DISABLED);
		refuse(registry, "/api/admin/pricing/**", ErrorCode.PRICING_DISABLED);
	}

	private static void refuse(InterceptorRegistry registry, String routes, ErrorCode code) {
		registry.addInterceptor(new HandlerInterceptor() {
			@Override
			public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
				if (handler instanceof HandlerMethod) {
					throw new AppException(code);
				}
				return true;
			}
		}).addPathPatterns(routes).order(AFTER_PERMISSIONS);
	}
}
