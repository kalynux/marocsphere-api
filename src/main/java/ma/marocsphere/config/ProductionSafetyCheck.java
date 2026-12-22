package ma.marocsphere.config;

import java.util.ArrayList;
import java.util.List;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Settings that are fine on a laptop and dangerous in production. When {@code APP_ENV=production}
 * the app refuses to start and lists every one that is wrong, like jovi-mall's boot guards
 * (its mock upload scanner refuses to boot in production).
 *
 * <p>Image storage must be R2 (3.3). The payment and shipping fakes (D-49) add their own rule here when 3.12 / 3.13 land:
 * a fake must never run in production.
 */
@Component
public class ProductionSafetyCheck {

	private final AppProperties app;
	private final AuthCookieProperties cookie;
	private final StorageProperties storage;

	public ProductionSafetyCheck(AppProperties app, AuthCookieProperties cookie, StorageProperties storage) {
		this.app = app;
		this.cookie = cookie;
		this.storage = storage;
	}

	@PostConstruct
	void check() {
		if (!"production".equalsIgnoreCase(app.environment())) {
			return;
		}
		List<String> problems = new ArrayList<>();
		if (!cookie.secure()) {
			problems.add("AUTH_COOKIE_SECURE must be true in production (the session cookie would travel over plain HTTP)");
		}
		if (!cookie.hasDomain()) {
			problems.add("AUTH_COOKIE_DOMAIN must be set in production (e.g. .marocsphere.com), or the dashboards cannot share the login (D-40)");
		}
		if (storage.provider() != StorageProperties.Provider.R2) {
			problems.add("STORAGE_PROVIDER must be r2 in production (local files are lost when the container is replaced)");
		}
		if (!storage.publicBaseUrl().startsWith("https://")) {
			problems.add("STORAGE_PUBLIC_BASE_URL must be https in production (browsers block http images on an https page)");
		}
		if (!problems.isEmpty()) {
			throw new IllegalStateException("Unsafe production configuration: " + String.join("; ", problems));
		}
	}
}
