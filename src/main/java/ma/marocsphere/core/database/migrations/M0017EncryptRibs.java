package ma.marocsphere.core.database.migrations;

import ma.marocsphere.core.database.Migration;
import ma.marocsphere.modules.payouts.services.PayoutRibs;
import org.springframework.stereotype.Component;

/**
 * Encrypts the RIBs stored before launch plan P1.11 (D-81), in {@code payout_accounts} and in the copy each
 * payout keeps: {@code rib} becomes {@code ribEncrypted} and {@code ribLast4}. They are kept as they were
 * typed, a wrong check key included.
 */
@Component
public class M0017EncryptRibs implements Migration {

	private final PayoutRibs ribs;

	public M0017EncryptRibs(PayoutRibs ribs) {
		this.ribs = ribs;
	}

	@Override
	public String id() {
		return "0017-encrypt-ribs";
	}

	@Override
	public String description() {
		return "the RIBs saved before are readable in the database, and are not shown any more";
	}

	@Override
	public void apply(Context ctx) {
		PayoutRibs.Result result = ribs.encryptAll(ctx.dryRun());
		ctx.log().info("{} {} RIBs", ctx.dryRun() ? "would encrypt" : "encrypted", result.done());
	}
}
