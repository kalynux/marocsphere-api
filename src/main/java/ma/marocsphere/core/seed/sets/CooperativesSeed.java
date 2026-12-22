package ma.marocsphere.core.seed.sets;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import org.bson.Document;
import org.springframework.stereotype.Component;

/** A few cooperatives (ADR-001 § 5), so sign-up's cooperative search finds something. Fictional. */
@Component
public class CooperativesSeed implements SeedSet {

	/** Referenced by {@link AccountsSeed}: artisans 1 and 3 belong to these. */
	static final int POTTERY_SAFI = 1;
	static final int WEAVING_TAZNAKHT = 2;
	static final int ZELLIGE_FES = 3;

	@Override
	public String id() {
		return "01-cooperatives";
	}

	@Override
	public void apply(SeedContext ctx) {
		cooperative(ctx, POTTERY_SAFI, "Coopérative Poterie de Safi", "Safi");
		cooperative(ctx, WEAVING_TAZNAKHT, "Coopérative de Tissage de Taznakht", "Taznakht");
		cooperative(ctx, ZELLIGE_FES, "Coopérative Zellige de Fès", "Fès");
	}

	private static void cooperative(SeedContext ctx, int n, String name, String city) {
		ctx.insertIfAbsent(Collections.COOPERATIVES, new Document("_id", SeedIds.of(SeedIds.COOPERATIVES, n))
			.append("name", name)
			.append("nameKey", NameKey.of(name))
			.append("city", city)
			.append("createdByUserId", null));
	}
}
