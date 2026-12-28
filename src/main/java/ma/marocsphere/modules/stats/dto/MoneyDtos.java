package ma.marocsphere.modules.stats.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** What {@code GET /api/admin/stats/money} answers (P3.3, D-91). Amounts in centimes of {@code currency}. */
public final class MoneyDtos {

	private MoneyDtos() {
	}

	/**
	 * The money of a period or of one month, each amount on the day it moved.
	 *
	 * @param payments how many payments were charged
	 * @param charged what clients were charged, shipping included
	 * @param shipping the part of {@code charged} that pays the carriers, before refunds
	 * @param refunded what clients were given back
	 * @param commission MarocSphere's share of the sales closed (done, or cancelled with money kept), less that of later refunds
	 * @param fees what the payment service kept on the payments charged
	 * @param paymentsWithoutFee payments charged whose fee is not known: {@code fees} is too low while there are some
	 * @param net {@code commission} less {@code fees}; may be negative
	 * @param paidOut what artisans and guides were paid
	 */
	public record Figures(long payments, long charged, long shipping, long refunded, long commission, long fees,
			long paymentsWithoutFee, long net, long paidOut) {

		public static final Figures NONE = new Figures(0, 0, 0, 0, 0, 0, 0, 0, 0);

		public Figures plus(Figures o) {
			return new Figures(payments + o.payments, charged + o.charged, shipping + o.shipping, refunded + o.refunded,
					commission + o.commission, fees + o.fees, paymentsWithoutFee + o.paymentsWithoutFee, net + o.net,
					paidOut + o.paidOut);
		}
	}

	/** One month ({@code 2026-12}); the first and the last hold only their days of the period. */
	public record Month(String month, Figures figures) {
	}

	/**
	 * What artisans and guides are owed now, whatever the period: {@code held} until the hold ends,
	 * {@code available} for the next payout, {@code inPayout} while a payout is being made.
	 */
	public record Owed(long held, long available, long inPayout) {
	}

	/** Made in the period, by their status now: every status, 0 included. */
	public record ByStatus(long total, Map<String, Long> byStatus) {
	}

	/**
	 * An artisan or a guide with sales closed in the period (done, or cancelled with money kept). {@code sales}: what clients paid for them and kept
	 * paid, shipping left out. {@code name}: null when the account has none any more.
	 */
	public record Seller(String id, String name, long count, long sales, long commission) {
	}

	public record Money(Instant generatedAt, LocalDate from, LocalDate to, String timezone, String currency,
			Figures totals, List<Month> months, Owed owed, ByStatus orders, ByStatus bookings, List<Seller> topArtisans,
			List<Seller> topGuides) {
	}
}
