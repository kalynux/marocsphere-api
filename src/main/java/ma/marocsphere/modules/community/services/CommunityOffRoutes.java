package ma.marocsphere.modules.community.services;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.config.CommunityProperties;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * With {@code COMMUNITY_ENABLED=false} every public and client route of the community says that it is off (D-103),
 * like the AI's ({@code AiOffRoutes}). The staff routes stay: what was posted still has to be looked after.
 */
@Configuration
public class CommunityOffRoutes implements WebMvcConfigurer {

	private final CommunityProperties settings;

	public CommunityOffRoutes(CommunityProperties settings) {
		this.settings = settings;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		if (!settings.isOff()) {
			return;
		}
		registry.addInterceptor(new HandlerInterceptor() {
			@Override
			public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
				if (handler instanceof HandlerMethod) {
					throw new AppException(ErrorCode.COMMUNITY_DISABLED);
				}
				return true;
			}
		}).addPathPatterns("/api/public/community/**", "/api/client/community/**");
	}
}
