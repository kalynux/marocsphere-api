package ma.marocsphere.core.seed.sets;

import java.time.Instant;
import java.util.Date;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * Bank accounts to pay artisan1 and guide1 on (3.12), so a payout can be tried at once; the
 * others have none, to show {@code PAYOUT_ACCOUNT_MISSING}. The RIBs are made up (bank code 999
 * does not exist). No earnings are seeded: they come from bookings that close.
 */
@Component
public class PayoutAccountsSeed implements SeedSet {

	static final Instant SAVED = Instant.parse("2026-12-01T09:00:00Z");

	@Override
	public String id() {
		return "12-payout-accounts";
	}

	@Override
	public void apply(SeedContext ctx) {
		account(ctx, 1, "ARTISAN", SeedIds.of(SeedIds.ARTISANS, 1), 6, "Fatima Zahra", "999000000000000000000106");
		account(ctx, 2, "GUIDE", SeedIds.of(SeedIds.GUIDES, 1), 9, "Hassan Idrissi", "999000000000000000000109");
	}

	private static void account(SeedContext ctx, int n, String type, ObjectId beneficiaryId, int user, String holder,
			String rib) {
		ctx.insertIfAbsent(Collections.PAYOUT_ACCOUNTS, new Document("_id", SeedIds.of(SeedIds.PAYOUT_ACCOUNTS, n))
			.append("version", 0L)
			.append("beneficiaryType", type)
			.append("beneficiaryId", beneficiaryId)
			.append("userId", AccountsSeed.userId(user))
			.append("holderName", holder)
			.append("bankName", "Banque fictive (démo)")
			.append("rib", rib)
			.append("createdAt", Date.from(SAVED))
			.append("updatedAt", Date.from(SAVED)));
	}
}
