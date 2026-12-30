package ma.marocsphere.core.jobs;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.scheduling.support.CronExpression;

/**
 * Every background job (launch plan P1.13, D-85), under the name of its lock, with how long it may go without
 * ending a run before the owner is warned: several of its runs, so that one bad run is not called late (one, for
 * the backup: a day without it is a day that can be lost).
 * {@code JobsTests} fails when a scheduled job is missing here.
 *
 * <p>The backup (P1.12, D-87) is the one job that does not run in the API: its container writes the same record.
 */
public enum Job {

	BOOKINGS_EXPIRE_UNPAID("bookings-expire-unpaid", Duration.ofMinutes(30)),
	BOOKINGS_EXPIRE_UNCONFIRMED("bookings-expire-unconfirmed", Duration.ofMinutes(30)),
	BOOKINGS_AUTO_COMPLETE("bookings-auto-complete", Duration.ofHours(3)),
	BOOKINGS_REMIND("bookings-remind", Duration.ofMinutes(30)),
	ORDERS_EXPIRE_UNPAID("orders-expire-unpaid", Duration.ofMinutes(30)),
	ORDERS_CANCEL_UNSHIPPED("orders-cancel-unshipped", Duration.ofHours(3)),
	ORDERS_REMIND("orders-remind", Duration.ofHours(3)),
	REVIEWS_INVITE("reviews-invite", Duration.ofHours(3)),
	REPORTS_ERASE("reports-erase", Duration.ofDays(3)),
	POSTS_DELETE_DRAFTS("posts-delete-drafts", Duration.ofDays(3)),
	DEPARTURES_DECIDE("departures-decide", Duration.ofHours(3)),
	DEPARTURES_REMIND("departures-remind", Duration.ofHours(3)),
	TRIPS_ERASE("trips-erase", Duration.ofDays(3)),
	SHIPMENTS_TRACK("shipments-track", Duration.ofHours(6)),
	EARNINGS_RELEASE("earnings-release", Duration.ofHours(3)),
	/** Late one hour after the 1st or the 15th at 07:00, however long ago the last run. */
	PAYOUTS_PREPARE("payouts-prepare", Duration.ofHours(1), PayoutDays.CRON),
	FX_RATES_REFRESH("fx-rates-refresh", Duration.ofHours(3)),
	MAIL_SEND("mail-send", Duration.ofMinutes(20)),
	/** Once a day, by {@code deploy/backup/backup.sh}, which knows this name. Two hours to make it. */
	DATABASE_BACKUP("database-backup", Duration.ofHours(26), true);

	/** When payouts are prepared (D-46). */
	public static final class PayoutDays {

		public static final String CRON = "0 0 7 1,15 * *";
		public static final String ZONE = "Africa/Casablanca";

		private PayoutDays() {
		}
	}

	/** What a backup missed while the server was away may take, once it is back. */
	private static final Duration TO_CATCH_UP = Duration.ofHours(1);

	private final String lock;
	private final Duration patience;
	private final CronExpression calendar;
	private final boolean outsideTheApi;

	Job(String lock, Duration patience) {
		this(lock, patience, false);
	}

	Job(String lock, Duration patience, boolean outsideTheApi) {
		this.lock = lock;
		this.patience = patience;
		this.calendar = null;
		this.outsideTheApi = outsideTheApi;
	}

	Job(String lock, Duration patience, String cron) {
		this.lock = lock;
		this.patience = patience;
		this.calendar = CronExpression.parse(cron);
		this.outsideTheApi = false;
	}

	/** The name of its lock, of its record and of its alerts. */
	public String lock() {
		return lock;
	}

	/** Run by a container of its own, on a server only. It cannot tell its failures: {@link JobCheck} does. */
	boolean outsideTheApi() {
		return outsideTheApi;
	}

	/**
	 * When it is late, if no run ends after {@code last}. A job that runs every few minutes catches up by itself when
	 * the API starts again, so it counts from there. A payout date that passed meanwhile does not come back. The
	 * backup does not depend on the API, which is deployed often: a start only leaves it the time to make up for a
	 * night when the whole server was away.
	 */
	Instant lateAt(Instant last, Instant apiStartedAt) {
		if (calendar != null) {
			return calendar.next(last.atZone(ZoneId.of(PayoutDays.ZONE))).toInstant().plus(patience);
		}
		if (outsideTheApi) {
			return latest(last.plus(patience), apiStartedAt.plus(TO_CATCH_UP));
		}
		return latest(last, apiStartedAt).plus(patience);
	}

	private static Instant latest(Instant one, Instant other) {
		return one.isAfter(other) ? one : other;
	}
}
