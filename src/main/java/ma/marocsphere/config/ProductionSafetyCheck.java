package ma.marocsphere.config;

import java.util.ArrayList;
import java.util.List;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Settings that are fine on a laptop and dangerous on the internet. The app refuses to start and
 * lists every one that is wrong, like jovi-mall's boot guards (its mock upload scanner refuses to
 * boot in production).
 *
 * <p>Hosted ({@code APP_ENV} preview or production): the session cookie must be Secure and on the
 * parent domain (D-40), images on R2 over https (3.3), the mails' links on https and the mail server
 * reached over an encrypted connection (launch plan P1.1).
 *
 * <p>Production only: no stand-in. The fake payment provider (D-49, 3.5) and Stripe test keys
 * (3.12, D-67), the fake AI (3.9), the shipping fake, the fake display rates (3.13, D-68) and the
 * fake mailer (P1.1, D-79) are refused, so production cannot start until the DHL account exists (D-49); nor does it
 * start without error tracking (P1.13, D-85). A preview keeps them,
 * and the frontends say so in a banner (D-73, {@code GET /api/public/platform}).
 */
@Component
public class ProductionSafetyCheck {

	private final AppProperties app;
	private final AuthCookieProperties cookie;
	private final StorageProperties storage;
	private final PaymentProperties payments;
	private final AiProperties ai;
	private final ShippingProperties shipping;
	private final FxProperties fx;
	private final EmailProperties email;
	private final AppLinksProperties links;
	private final MonitoringProperties monitoring;

	public ProductionSafetyCheck(AppProperties app, AuthCookieProperties cookie, StorageProperties storage,
			PaymentProperties payments, AiProperties ai, ShippingProperties shipping, FxProperties fx,
			EmailProperties email, AppLinksProperties links, MonitoringProperties monitoring) {
		this.app = app;
		this.cookie = cookie;
		this.storage = storage;
		this.payments = payments;
		this.ai = ai;
		this.shipping = shipping;
		this.fx = fx;
		this.email = email;
		this.links = links;
		this.monitoring = monitoring;
	}

	@PostConstruct
	void check() {
		if (!app.isHosted()) {
			return;
		}
		String env = app.environment();
		List<String> problems = new ArrayList<>();
		if (!cookie.secure()) {
			problems.add("AUTH_COOKIE_SECURE must be true in " + env + " (the session cookie would travel over plain HTTP)");
		}
		if (!cookie.hasDomain()) {
			problems.add("AUTH_COOKIE_DOMAIN must be set in " + env
					+ " (e.g. .marocsphere.com), or the dashboards cannot share the login (D-40)");
		}
		if (storage.provider() != StorageProperties.Provider.R2) {
			problems.add("STORAGE_PROVIDER must be r2 in " + env + " (local files are lost when the container is replaced)");
		}
		if (!storage.publicBaseUrl().startsWith("https://")) {
			problems.add("STORAGE_PUBLIC_BASE_URL must be https in " + env + " (browsers block http images on an https page)");
		}
		if (!links.isHttps()) {
			problems.add("SITE_URL, PARTNER_URL and ADMIN_URL must be https in " + env + " (the mails link to them)");
		}
		if (email.provider() == EmailProperties.Provider.SMTP
				&& (email.smtp().security() == EmailProperties.Security.NONE || !email.smtp().signsIn())) {
			problems.add("SMTP_SECURITY must be starttls or tls, with SMTP_USERNAME and SMTP_PASSWORD, in " + env
					+ " (none is for the local mail catcher)");
		}
		if (email.provider() == EmailProperties.Provider.SMTP && email.fromAddress().endsWith("@example.com")) {
			problems.add("EMAIL_FROM_ADDRESS must be set in " + env + " (it is still the example)");
		}
		if (app.isProduction()) {
			if (payments.provider() == PaymentProperties.Provider.FAKE) {
				problems.add("PAYMENT_PROVIDER must be stripe in production (the fake takes no money)");
			}
			if (payments.usesStripeTestKey()) {
				problems.add("STRIPE_SECRET_KEY must be a live key (sk_live_…) in production: a test key takes no money");
			}
			if (ai.provider() == AiProperties.Provider.FAKE) {
				problems.add("AI_PROVIDER must be n8n or none in production (the fake assistant answers canned text)");
			}
			if (shipping.carrier() == ShippingProperties.Carrier.FAKE) {
				problems.add("SHIPPING_CARRIER must be dhl in production (the fake books no parcel); DHL comes with its account");
			}
			if (fx.provider() == FxProperties.Provider.FAKE) {
				problems.add("FX_PROVIDER must be url or none in production (the fake shows made-up EUR / USD prices)");
			}
			if (email.provider() == EmailProperties.Provider.FAKE) {
				problems.add("EMAIL_PROVIDER must be smtp in production (the fake sends no mail)");
			}
			if (!monitoring.tracksErrors()) {
				problems.add("ERROR_TRACKING_DSN must be set in production (nobody would hear of an error)");
			}
			if (!email.hasCompany()) {
				problems.add("EMAIL_COMPANY_NAME and EMAIL_COMPANY_ADDRESS must be set in production (the legal footer "
						+ "of every mail)");
			}
		}
		if (!problems.isEmpty()) {
			throw new IllegalStateException("Unsafe " + env + " configuration: " + String.join("; ", problems));
		}
	}

}
