package ma.marocsphere.core.seed.sets;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.cooperatives.models.CooperativePage;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * A few cooperatives (ADR-001 § 5), so sign-up's cooperative search finds something. Fictional. On a preview each has its
 * page (D-211), which says so; no licence, since an invented one could be taken for a real one. The points are
 * approximate: the crafts' quarter of the town.
 */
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
		if (ctx.staff()) {
			return; // a laptop or a test: no page yet, as in real life
		}
		page(ctx, POTTERY_SAFI, Craft.POTTERY, 32.3022, -9.2366, new CooperativePage.Texts(
				"Coopérative fictive, pour la démonstration. Des potiers de la colline de Safi partagent leurs fours et leur argile, et ouvrent leurs ateliers aux voyageurs.",
				"A fictional cooperative, for the demonstration. Potters of the hill of Safi share their kilns and their clay, and open their workshops to travellers.",
				"تعاونية خيالية لأغراض العرض. يتقاسم خزافو تلة آسفي أفرانهم وطينهم ويفتحون ورشاتهم للمسافرين."));
		page(ctx, WEAVING_TAZNAKHT, Craft.CARPETS, 30.5770, -7.2030, new CooperativePage.Texts(
				"Coopérative fictive, pour la démonstration. Des tisseuses de Taznakht travaillent la laine du pays, de la tonte au tapis noué.",
				"A fictional cooperative, for the demonstration. Weavers of Taznakht work the local wool, from the shearing to the knotted rug.",
				"تعاونية خيالية لأغراض العرض. تشتغل نساجات تازناخت على صوف المنطقة، من الجز إلى الزربية المعقودة."));
		page(ctx, ZELLIGE_FES, Craft.ZELLIGE, 34.0590, -4.9560, new CooperativePage.Texts(
				"Coopérative fictive, pour la démonstration. Des maîtres du zellige taillent chaque pièce à la main et transmettent leur métier.",
				"A fictional cooperative, for the demonstration. Zellige masters cut each piece by hand and pass on their craft.",
				"تعاونية خيالية لأغراض العرض. يقطع معلمو الزليج كل قطعة يدويا وينقلون حرفتهم."));
	}

	private static void page(SeedContext ctx, int n, Craft craft, double latitude, double longitude,
			CooperativePage.Texts story) {
		// Published only with the page: one that staff took off the site keeps its page, and stays off.
		Document page = new Document("page", ctx.toDocument(new CooperativePage(story, List.of(craft), null, null,
				new CooperativePage.Contact(null, null, null), new CooperativePage.Point(latitude, longitude))))
			.append("publishedAt", ctx.now());
		ctx.correct(Collections.COOPERATIVES, SeedIds.of(SeedIds.COOPERATIVES, n), new Document("page", null), page);
	}

	private static void cooperative(SeedContext ctx, int n, String name, String city) {
		ctx.insertIfAbsent(Collections.COOPERATIVES, new Document("_id", SeedIds.of(SeedIds.COOPERATIVES, n))
			.append("name", name)
			.append("nameKey", NameKey.of(name))
			.append("city", city)
			.append("createdByUserId", null));
	}
}
