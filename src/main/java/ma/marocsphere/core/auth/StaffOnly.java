package ma.marocsphere.core.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * On every {@code /api/admin} controller (3.10): only staff get in at all; each method then names
 * its {@link RequiresPermission}. The same rule as the URL one in {@code SecurityConfig}, so a
 * controller placed under the wrong prefix is still protected.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAnyRole('DEVELOPER','SUPER_ADMIN','ADMIN','ADMIN_DATA','SUPPORT')")
public @interface StaffOnly {
}
