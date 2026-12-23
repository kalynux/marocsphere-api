package ma.marocsphere.modules.staff.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Every {@code /api/admin} route goes through {@link PermissionInterceptor} (3.10). */
@Configuration
public class StaffWebConfig implements WebMvcConfigurer {

	private final PermissionInterceptor permissions;

	public StaffWebConfig(PermissionInterceptor permissions) {
		this.permissions = permissions;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(permissions).addPathPatterns("/api/admin/**");
	}
}
