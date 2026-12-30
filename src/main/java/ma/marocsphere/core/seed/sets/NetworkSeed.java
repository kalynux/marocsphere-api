package ma.marocsphere.core.seed.sets;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import org.bson.Document;
import org.springframework.stereotype.Component;

/** Invented partners that say so (D-216). None has a link, and the agency's licence was not seen: it can sell nothing. */
@Component
public class NetworkSeed implements SeedSet {

	@Override
	public String id() {
		return "20-network";
	}

	@Override
	public void apply(SeedContext ctx) {
		partner(ctx, 1, "HOST", "HOTE-MARRAKECH-001", "Riad fictif");
		partner(ctx, 2, "AMBASSADOR", "AMB-MARRAKECH-001", "Ambassadeur fictif");
		partner(ctx, 3, "ANIMATOR", "ANI-MARRAKECH-001", "Animatrice fictive");
		partner(ctx, 4, "AGENCY", "AGE-MARRAKECH-001", "Agence fictive");
	}

	private static void partner(SeedContext ctx, int n, String kind, String code, String name) {
		ctx.insertIfAbsent(Collections.NETWORK_PARTNERS, new Document("_id", SeedIds.of(SeedIds.NETWORK_PARTNERS, n))
			.append("version", 0L)
			.append("kind", kind)
			.append("code", code)
			.append("name", name)
			.append("city", "Marrakech")
			.append("cityKey", NameKey.of("Marrakech"))
			.append("receiptCount", 0)
			.append("createdAt", ctx.now()));
	}
}
