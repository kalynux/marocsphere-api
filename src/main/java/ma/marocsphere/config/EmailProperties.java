package ma.marocsphere.config;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Emails (launch plan P1.1, D-79).
 *
 * <ul>
 *   <li>{@code EMAIL_PROVIDER=fake}: nothing is sent, the mails are kept in memory. For a laptop
 *       and the tests. Refused in production ({@link ProductionSafetyCheck}).</li>
 *   <li>{@code EMAIL_PROVIDER=smtp}: a mail server ({@code SMTP_*}). Gmail today; in
 *       {@code docker-compose.dev.yml}, the local mail catcher.</li>
 * </ul>
 *
 * {@code EMAIL_ALLOW_LIST}: outside production, the only addresses that get mail ({@code a@example.com},
 * or {@code @example.com} for a whole domain). A preview is public, so there an empty list lets nobody
 * through; on a laptop an empty list means no limit.
 */
@Validated
@ConfigurationProperties("marocsphere.email")
public record EmailProperties(
		@NotNull(message = "EMAIL_PROVIDER must be fake or smtp") Provider provider,
		String fromAddress,
		String fromName,
		String replyTo,
		List<String> allowList,
		String companyName,
		String companyAddress,
		@NotNull(message = "The SMTP_* settings are missing") @Valid Smtp smtp) {

	private static final String ADDRESS = "^[^@\\s<>,;]+@[^@\\s<>,;]+\\.[^@\\s<>,;]+$";

	public enum Provider {
		FAKE, SMTP
	}

	/** How the connection to the mail server is protected. */
	public enum Security {
		/** Starts in clear, then must switch to TLS (port 587). */
		STARTTLS,
		/** TLS from the first byte (port 465). */
		TLS,
		/** In clear: the local mail catcher only, refused on a hosted environment. */
		NONE
	}

	public record Smtp(
			String host,
			@Min(value = 1, message = "SMTP_PORT must be a port number")
			@Max(value = 65535, message = "SMTP_PORT must be a port number") int port,
			@NotNull(message = "SMTP_SECURITY must be starttls, tls or none") Security security,
			String username,
			String password,
			@NotNull(message = "SMTP_CONNECT_TIMEOUT must be a duration such as 10s") Duration connectTimeout,
			@NotNull(message = "SMTP_TIMEOUT must be a duration such as 30s") Duration timeout) {

		public boolean signsIn() {
			return !blank(username);
		}
	}

	public EmailProperties {
		allowList = allowList == null ? List.of()
				: allowList.stream().map(a -> a.trim().toLowerCase(Locale.ROOT)).filter(a -> !a.isEmpty()).toList();
	}

	@AssertTrue(message = "EMAIL_PROVIDER=smtp needs SMTP_HOST")
	public boolean isSmtpHostComplete() {
		return provider != Provider.SMTP || (smtp != null && !blank(smtp.host()));
	}

	@AssertTrue(message = "SMTP_USERNAME and SMTP_PASSWORD go together")
	public boolean isSmtpSignInComplete() {
		return smtp == null || blank(smtp.username()) == blank(smtp.password());
	}

	@AssertTrue(message = "EMAIL_FROM_ADDRESS must be an email address")
	public boolean isFromAddressValid() {
		return isAddress(fromAddress);
	}

	@AssertTrue(message = "EMAIL_REPLY_TO must be an email address, or left out")
	public boolean isReplyToValid() {
		return blank(replyTo) || isAddress(replyTo);
	}

	@AssertTrue(message = "EMAIL_ALLOW_LIST holds addresses (a@example.com) or domains (@example.com)")
	public boolean isAllowListValid() {
		return allowList.stream().allMatch(a -> isAddress(a) || (a.startsWith("@") && isAddress("x" + a)));
	}

	public boolean hasReplyTo() {
		return !blank(replyTo);
	}

	/** Whether the legal footer is complete. */
	public boolean hasCompany() {
		return !blank(companyName) && !blank(companyAddress);
	}

	public static boolean isAddress(String s) {
		return s != null && s.matches(ADDRESS);
	}

	/** Whether the list names this address or its domain. */
	public boolean allows(String address) {
		String a = address.toLowerCase(Locale.ROOT);
		return allowList.contains(a) || allowList.contains(a.substring(a.lastIndexOf('@')));
	}

	/** Never the password. */
	@Override
	public String toString() {
		return "EmailProperties[provider=" + provider + "]";
	}

	private static boolean blank(String s) {
		return s == null || s.isBlank();
	}
}
