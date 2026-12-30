package ma.marocsphere.core.seed.sets;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.springframework.stereotype.Component;

/** One invented passport that says so (D-215), of the tajine of Safi. */
@Component
public class PassportsSeed implements SeedSet {

	@Override
	public String id() {
		return "19-passports";
	}

	@Override
	public void apply(SeedContext ctx) {
		LocalDate today = LocalDate.ofInstant(ctx.now().toInstant(), ZoneId.systemDefault());
		Date declared = date(today.minusDays(3));
		Date verified = date(today);
		ctx.insertIfAbsent(Collections.PASSPORTS, new Document("_id", SeedIds.of(SeedIds.PASSPORTS, 1)).append("version", 0L)
			.append("number", 1)
			.append("productId", SeedIds.of(SeedIds.PRODUCTS, 1))
			.append("artisanId", SeedIds.of(SeedIds.ARTISANS, 1))
			.append("name", "Tajine émaillé (exemple fictif)")
			.append("uniquePiece", true)
			.append("facts", List.of(fact("MAKER", "Artisane fictive, pour la démonstration", declared, verified),
					fact("PLACE", "Atelier fictif, Safi", declared, verified),
					fact("MATERIAL", "Argile de Safi, émail vert", declared, null),
					fact("TECHNIQUE", "Tourné à la main, deux cuissons", declared, null),
					fact("WORK_TIME", "3 heures, séchage et cuisson à part", declared, null)))
			.append("words", "Texte d’exemple : ici, l’artisane raconte son travail avec ses mots.")
			.append("nameAgreedOn", declared)
			.append("publishedAt", ctx.now()));
	}

	private static Document fact(String kind, String value, Date declaredOn, Date verifiedOn) {
		Document fact = new Document("kind", kind).append("value", value).append("declaredOn", declaredOn);
		return verifiedOn == null ? fact : fact.append("verifiedOn", verifiedOn);
	}

	/** As the API stores a day without an hour. */
	private static Date date(LocalDate day) {
		return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}
}
