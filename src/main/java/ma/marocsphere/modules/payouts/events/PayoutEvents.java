package ma.marocsphere.modules.payouts.events;

import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutAccount;

/** What the payouts module tells the rest of the app (3.12): notifications listen. */
public final class PayoutEvents {

	private PayoutEvents() {
	}

	/** The transfer was made. */
	public record Paid(Payout payout) {
	}

	/** The artisan or guide saved a bank account; {@code first}: they had none before. */
	public record AccountChanged(PayoutAccount account, boolean first) {
	}
}
