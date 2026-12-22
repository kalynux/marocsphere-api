package ma.marocsphere.core.seed.sets;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * Experiences of the seeded guides (3.4), both certified and available, so the published ones are
 * on the marketplace. No images: the frontends show their placeholder. Fictional.
 *
 * <pre>
 *   guide 1 (Marrakech)   1 médina walk (cultural)   2 cooking class (culinary)
 *   guide 2 (Fès)         3 Fès el-Bali (historical) 4 Middle Atlas hike (nature, draft: no price yet)
 * </pre>
 */
@Component
public class ExperiencesSeed implements SeedSet {

	static final Instant PUBLISHED = Instant.parse("2026-12-02T09:00:00Z");

	@Override
	public String id() {
		return "05-experiences";
	}

	@Override
	public void apply(SeedContext ctx) {
		published(ctx, 1, base(1, 1, "Les secrets de la médina", ExperienceCategory.CULTURAL, "Marrakech",
				"Devant le café de France, place Jemaa el-Fna", 180, List.of("fr", "en"), 8, 30_000L)
			.append("description", "Souks, fondouks et ateliers cachés de la vieille ville.")
			.append("included", List.of("Thé à la menthe", "Entrée de la médersa Ben Youssef"))
			.append("notIncluded", List.of("Achats dans les souks"))
			.append("program", "Place Jemaa el-Fna\nSouk des teinturiers\nMédersa Ben Youssef\nThé sur une terrasse"));
		published(ctx, 2, base(2, 1, "Cours de cuisine marocaine", ExperienceCategory.CULINARY, "Marrakech",
				"Riad Dar Zitoun, derb Sidi Bouloukat", 240, List.of("fr", "en", "ar"), 6, 55_000L)
			.append("description", "Marché, épices, puis tajine et pastilla préparés ensemble.")
			.append("included", List.of("Ingrédients", "Repas", "Recettes"))
			.append("notIncluded", List.of("Transport"))
			.append("program", "Marché aux épices\nPréparation du tajine\nDéjeuner"));
		published(ctx, 3, base(3, 2, "Fès el-Bali, mille ans d'histoire", ExperienceCategory.HISTORICAL, "Fès",
				"Bab Boujloud, côté intérieur", 210, List.of("fr", "es"), 10, 35_000L)
			.append("description", "La Qaraouiyine, les tanneries de Chouara et les médersas.")
			.append("included", List.of("Entrée de la médersa Bou Inania"))
			.append("notIncluded", List.of("Déjeuner"))
			.append("program", "Bab Boujloud\nMédersa Bou Inania\nQaraouiyine (extérieur)\nTanneries de Chouara"));
		ctx.insertIfAbsent(Collections.EXPERIENCES, base(4, 2, "Randonnée dans le Moyen Atlas", ExperienceCategory.NATURE,
				"Ifrane", null, 360, List.of("fr"), 12, null)
			.append("description", "Cèdres, singes magots et lacs de montagne.")
			.append("status", "DRAFT"));
	}

	private static void published(SeedContext ctx, int n, Document experience) {
		ctx.insertIfAbsent(Collections.EXPERIENCES, experience.append("status", "PUBLISHED")
			.append("publishedAt", Date.from(PUBLISHED.plusSeconds(n * 3600L))));
	}

	private static Document base(int n, int guide, String title, ExperienceCategory category, String city,
			String meetingPoint, int minutes, List<String> languages, int seats, Long price) {
		return new Document("_id", SeedIds.of(SeedIds.EXPERIENCES, n))
			.append("version", 0L)
			.append("guideId", SeedIds.of(SeedIds.GUIDES, guide))
			.append("guideListed", true)
			.append("title", title)
			.append("category", category.name())
			.append("city", city)
			.append("cityKey", NameKey.of(city))
			.append("meetingPoint", meetingPoint)
			.append("durationMinutes", minutes)
			.append("languages", languages)
			.append("included", List.of())
			.append("notIncluded", List.of())
			.append("maxParticipants", seats)
			.append("pricePerPerson", price)
			.append("currency", "MAD")
			.append("minNoticeHours", 24)
			.append("images", List.of())
			.append("ratingAverage", 0.0)
			.append("ratingCount", 0)
			.append("bookingsCount", 0);
	}
}
