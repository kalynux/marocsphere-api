package ma.marocsphere.modules.payouts.events;

import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;

/** What the payouts module tells the rest of the app (3.12): notifications listen. */
public final class PayoutEvents {

	private PayoutEvents() {
	}

	/** The team has this transfer to make (P2.6). */
	public record Prepared(Payout payout) {
	}

	/** The transfer did not go through: its amount returns to the next payout (P2.6). */
	public record Failed(Payout payout) {
	}

	/** The transfer was made. */
	public record Paid(Payout payout) {
	}

	/** The artisan or guide saved a bank account; {@code first}: they had none before. */
	public record AccountChanged(PayoutAccount account, boolean first) {
	}
}
