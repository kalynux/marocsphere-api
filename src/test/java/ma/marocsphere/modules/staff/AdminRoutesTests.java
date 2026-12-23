package ma.marocsphere.modules.staff;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Every {@code /api/admin} route says which permission it needs (D-65). The interceptor refuses a
 * route without one at run time; this catches it before a release.
 */
class AdminRoutesTests extends ApiTest {

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping mapping;

	@Test
	void everyAdminRouteHasAPermissionRule() {
		List<String> missing = new java.util.ArrayList<>();
		int admin = 0;
		for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mapping.getHandlerMethods().entrySet()) {
			boolean isAdmin = e.getKey().getPatternValues().stream().anyMatch(p -> p.startsWith("/api/admin"));
			if (!isAdmin) {
				continue;
			}
			admin++;
			HandlerMethod h = e.getValue();
			// The skeleton tests' fake endpoints share one class across every prefix: no @StaffOnly there.
			boolean staffOnly = AnnotatedElementUtils.hasAnnotation(h.getBeanType(), StaffOnly.class)
					|| h.getBeanType().getSimpleName().equals("TestEndpoints");
			if (!h.hasMethodAnnotation(RequiresPermission.class) || !staffOnly) {
				missing.add(h.getBeanType().getSimpleName() + "." + h.getMethod().getName());
			}
		}
		assertThat(admin).isGreaterThan(50);
		assertThat(missing).as("admin handlers without @StaffOnly and @RequiresPermission").isEmpty();
	}
}
