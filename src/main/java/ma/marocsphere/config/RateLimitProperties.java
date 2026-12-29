package ma.marocsphere.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The limits against abuse (launch plan P1.10, D-82). Each one is written {@code calls/time}
 * ({@link Limit}).
 *
 * <p>Per internet address:
 * <ul>
 *   <li>{@code RATE_LIMIT_LOGIN} (30/10m), {@code RATE_LIMIT_SIGN_UP} (10/1h);</li>
 *   <li>{@code RATE_LIMIT_PUBLIC_SEARCH} (300/1m): the public lists, searches and slots together;</li>
 *   <li>{@code RATE_LIMIT_EMAIL_STOP} (30/10m): the link of a mail that stops a kind of mail.</li>
 * </ul>
 * Per account:
 * <ul>
 *   <li>{@code RATE_LIMIT_MESSAGES} (20/1m), {@code RATE_LIMIT_NEW_CONVERSATIONS} (30/1h),
 *       {@code RATE_LIMIT_SUPPORT_REQUESTS} (5/1h);</li>
 *   <li>{@code RATE_LIMIT_ASSISTANT} (10/1m): the messages to the AI assistant (D-203);
 *       {@code RATE_LIMIT_ASSISTANT_DAY} (10/1d): the same over a day (D-209);</li>
 *   <li>{@code RATE_LIMIT_REVIEWS} (10/1h), {@code RATE_LIMIT_REPORTS} (10/1h, P3.4), {@code RATE_LIMIT_UPLOADS} (60/10m),
 *       {@code RATE_LIMIT_PASSWORD_CHANGE} (10/1h);</li>
 *   <li>{@code RATE_LIMIT_POSTS} (10/1h): posts started; {@code RATE_LIMIT_COMMUNITY} (60/1m): likes, groups
 *       joined and left, people blocked, all together (P6.1).</li>
 * </ul>
 * The AI assistant for everybody together (D-209): {@code RATE_LIMIT_ASSISTANT_TOTAL} (300/1d), the most the model may
 * cost in a day. Past it the assistant answers {@code 503 ASSISTANT_UNAVAILABLE}.
 *
 * <p>Error reports of the apps (P1.13, D-85): {@code RATE_LIMIT_ERROR_REPORTS} (20/10m) per internet address,
 * {@code RATE_LIMIT_ERROR_REPORTS_TOTAL} (500/1h) for everybody together.
 *
 * <p>Forgotten password (P1.3, D-83):
 * <ul>
 *   <li>{@code RATE_LIMIT_PASSWORD_RESET_EMAIL} (3/1h) per email address, with or without an account;</li>
 *   <li>{@code RATE_LIMIT_PASSWORD_RESET} (10/1h) and {@code RATE_LIMIT_PASSWORD_RESET_CONFIRM} (30/10m) per
 *       internet address.</li>
 * </ul>
 * Confirmation of an address (P1.4, D-84):
 * <ul>
 *   <li>{@code RATE_LIMIT_EMAIL_LINK} (3/1h) per account: the mail sent again;</li>
 *   <li>{@code RATE_LIMIT_EMAIL_CONFIRM} (30/10m) per internet address: the link, and the one of a change.</li>
 * </ul>
 * Change of an address (P1.5, D-86): {@code RATE_LIMIT_EMAIL_CHANGE} (5/1h) per account, wrong passwords included.
 *
 * @param loginDelay the wait after wrong passwords on one account
 */
@Validated
@ConfigurationProperties("marocsphere.limits")
public record RateLimitProperties(
		@NotNull(message = "RATE_LIMIT_LOGIN " + Limit.EXPECTED) Limit login,
		@NotNull(message = "RATE_LIMIT_SIGN_UP " + Limit.EXPECTED) Limit signUp,
		@NotNull(message = "RATE_LIMIT_PUBLIC_SEARCH " + Limit.EXPECTED) Limit publicSearch,
		@NotNull(message = "RATE_LIMIT_EMAIL_STOP " + Limit.EXPECTED) Limit emailStop,
		@NotNull(message = "RATE_LIMIT_MESSAGES " + Limit.EXPECTED) Limit messages,
		@NotNull(message = "RATE_LIMIT_ASSISTANT " + Limit.EXPECTED) Limit assistant,
		@NotNull(message = "RATE_LIMIT_ASSISTANT_DAY " + Limit.EXPECTED) Limit assistantDay,
		@NotNull(message = "RATE_LIMIT_ASSISTANT_TOTAL " + Limit.EXPECTED) Limit assistantTotal,
		@NotNull(message = "RATE_LIMIT_NEW_CONVERSATIONS " + Limit.EXPECTED) Limit newConversations,
		@NotNull(message = "RATE_LIMIT_SUPPORT_REQUESTS " + Limit.EXPECTED) Limit supportRequests,
		@NotNull(message = "RATE_LIMIT_REVIEWS " + Limit.EXPECTED) Limit reviews,
		@NotNull(message = "RATE_LIMIT_REPORTS " + Limit.EXPECTED) Limit reports,
		@NotNull(message = "RATE_LIMIT_UPLOADS " + Limit.EXPECTED) Limit uploads,
		@NotNull(message = "RATE_LIMIT_POSTS " + Limit.EXPECTED) Limit posts,
		@NotNull(message = "RATE_LIMIT_COMMUNITY " + Limit.EXPECTED) Limit community,
		@NotNull(message = "RATE_LIMIT_PASSWORD_CHANGE " + Limit.EXPECTED) Limit passwordChange,
		@NotNull(message = "RATE_LIMIT_PASSWORD_RESET " + Limit.EXPECTED) Limit passwordReset,
		@NotNull(message = "RATE_LIMIT_PASSWORD_RESET_EMAIL " + Limit.EXPECTED) Limit passwordResetEmail,
		@NotNull(message = "RATE_LIMIT_PASSWORD_RESET_CONFIRM " + Limit.EXPECTED) Limit passwordResetConfirm,
		@NotNull(message = "RATE_LIMIT_EMAIL_LINK " + Limit.EXPECTED) Limit emailLink,
		@NotNull(message = "RATE_LIMIT_EMAIL_CHANGE " + Limit.EXPECTED) Limit emailChange,
		@NotNull(message = "RATE_LIMIT_EMAIL_CONFIRM " + Limit.EXPECTED) Limit emailConfirm,
		@NotNull(message = "RATE_LIMIT_ERROR_REPORTS " + Limit.EXPECTED) Limit errorReports,
		@NotNull(message = "RATE_LIMIT_ERROR_REPORTS_TOTAL " + Limit.EXPECTED) Limit errorReportsTotal,
		@NotNull(message = "LOGIN_FREE_TRIES, LOGIN_WAITS and LOGIN_ALERT_AFTER must be set") @Valid LoginDelay loginDelay) {

	/**
	 * @param freeTries {@code LOGIN_FREE_TRIES} (3): wrong passwords in a row without a wait
	 * @param waits {@code LOGIN_WAITS}: the wait after each one more; the last is the longest
	 * @param alertAfter {@code LOGIN_ALERT_AFTER} (10): the wrong password that sends a mail to the
	 * account's owner
	 */
	public record LoginDelay(
			@NotNull(message = "LOGIN_FREE_TRIES must be set")
			@Min(value = 1, message = "LOGIN_FREE_TRIES must be at least 1") Integer freeTries,
			@NotEmpty(message = "LOGIN_WAITS must hold at least one duration, such as 1m,2m,4m") List<Duration> waits,
			@NotNull(message = "LOGIN_ALERT_AFTER must be set")
			@Min(value = 1, message = "LOGIN_ALERT_AFTER must be at least 1") Integer alertAfter) {

		@AssertTrue(message = "LOGIN_WAITS must hold durations between 1 second and 23 hours")
		public boolean isWaitsInRange() {
			return waits == null || waits.stream()
				.allMatch(w -> w.compareTo(Duration.ofSeconds(1)) >= 0 && w.compareTo(Duration.ofHours(23)) <= 0);
		}

		/** The wait that follows this many wrong passwords in a row; zero while they are free. */
		public Duration after(int wrong) {
			return wrong <= freeTries ? Duration.ZERO : waits.get(Math.min(wrong - freeTries, waits.size()) - 1);
		}
	}
}
