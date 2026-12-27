package ma.marocsphere.core.jobs;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.scheduling.support.CronExpression;

/**
 * Every background job (launch plan P1.13, D-85), under the name of its lock, with how long it may go without
 * a success before the owner is warned: several of its runs, so that one bad run is not called late.
 * {@code JobsTests} fails when a scheduled job is missing here.
 */
public enum Job {

	BOOKINGS_EXPIRE_UNPAID("bookings-expire-unpaid", Duration.ofMinutes(30)),
	BOOKINGS_EXPIRE_UNCONFIRMED("bookings-expire-unconfirmed", Duration.ofMinutes(30)),
	BOOKINGS_AUTO_COMPLETE("bookings-auto-complete", Duration.ofHours(3)),
	ORDERS_EXPIRE_UNPAID("orders-expire-unpaid", Duration.ofMinutes(30)),
	ORDERS_CANCEL_UNSHIPPED("orders-cancel-unshipped", Duration.ofHours(3)),
	SHIPMENTS_TRACK("shipments-track", Duration.ofHours(6)),
	EARNINGS_RELEASE("earnings-release", Duration.ofHours(3)),
	/** Late one hour after the 1st or the 15th at 07:00, however long ago the last success. */
	PAYOUTS_PREPARE("payouts-prepare", Duration.ofHours(1), PayoutDays.CRON),
	FX_RATES_REFRESH("fx-rates-refresh", Duration.ofHours(3)),
	MAIL_SEND("mail-send", Duration.ofMinutes(20));

	/** When payouts are prepared (D-46). */
	public static final class PayoutDays {

		public static final String CRON = "0 0 7 1,15 * *";
		public static final String ZONE = "Africa/Casablanca";

		private PayoutDays() {
		}
	}

	private final String lock;
	private final Duration patience;
	private final CronExpression calendar;

	Job(String lock, Duration patience) {
		this.lock = lock;
		this.patience = patience;
		this.calendar = null;
	}

	Job(String lock, Duration patience, String cron) {
		this.lock = lock;
		this.patience = patience;
		this.calendar = CronExpression.parse(cron);
	}

	/** The name of its lock, of its record and of its alerts. */
	public String lock() {
		return lock;
	}

	/** When it is late, if nothing succeeds after {@code success}. */
	Instant lateAt(Instant success) {
		return calendar == null ? success.plus(patience)
				: calendar.next(success.atZone(ZoneId.of(PayoutDays.ZONE))).toInstant().plus(patience);
	}

	/**
	 * A job that runs every few minutes catches up by itself when the API starts again; a date that passed
	 * while it was down does not come back.
	 */
	boolean catchesUp() {
		return calendar == null;
	}
}
