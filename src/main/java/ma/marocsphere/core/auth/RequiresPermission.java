package ma.marocsphere.core.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * What a staff endpoint needs (3.10, D-64): the caller must hold <b>one of</b> these permissions,
 * else {@code 403 AUTH_FORBIDDEN} with {@code details.permission}. Every route under
 * {@code /api/admin} carries it ({@code AdminRoutesTests} fails the build otherwise).
 *
 * <p>Empty {@code value} with {@code inService = true}: the permission depends on the record (a
 * staff account's role), so the service checks it with {@code StaffAccess.require}.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresPermission {

	Permission[] value() default {};

	boolean inService() default false;

	/** A read that goes in the audit log like a write: someone's private messages (P3.4). */
	boolean auditRead() default false;
}
