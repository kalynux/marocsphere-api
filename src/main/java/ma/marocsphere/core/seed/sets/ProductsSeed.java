package ma.marocsphere.core.seed.sets;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.EnergySource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.MaterialSource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.PackagingType;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.ProductionType;
import ma.marocsphere.modules.catalog.sustainability.SustainabilityEngine;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * Products of the seeded artisans (3.3): sale only, workshop too, sold out, and one draft, some
 * with a sustainability assessment. No images: the frontends show their placeholder. Fictional.
 *
 * <pre>
 *   artisan 1 (Safi, pottery)     1 tajine (sale + workshop, assessed)   2 plate (sale)
 *   artisan 2 (Fès, leather)      3 bag (sale, assessed)                 4 babouches (sold out)
 *   artisan 3 (Taznakht, rugs)    5 rug (sale + workshop, assessed)      6 cushion (draft)
 * </pre>
 */
@Component
public class ProductsSeed implements SeedSet {

	static final Instant PUBLISHED = Instant.parse("2026-12-01T10:00:00Z");

	@Override
	public String id() {
		return "04-products";
	}

	@Override
	public void apply(SeedContext ctx) {
		product(ctx, 1, 1, "Tajine émaillé de Safi", "Tajine en terre cuite, émail vert traditionnel, cuit au four à bois.",
				ProductCategory.POTTERY_CERAMICS, List.of("argile", "émail"), "Tourné à la main, deux cuissons.",
				exported(sale(35_000, 12, 2_500, 32, 32, 25), "69120023", "Glazed earthenware cooking pot (tajine)", "Clay"),
				workshop(45_000, 120, 6, "Tournez votre propre bol avec Fatima.", "Safi"),
				assessed(ctx, ProductCategory.POTTERY_CERAMICS, MaterialSource.LOCAL, EnergySource.MIXED, PackagingType.RECYCLED,
						false, 80, 40.0));
		product(ctx, 2, 1, "Assiette décorée", "Assiette peinte à la main, motifs de Safi.", ProductCategory.POTTERY_CERAMICS,
				List.of("argile"), null,
				exported(sale(18_000, 30, 900, 28, 28, 6), "69120023", "Hand-painted earthenware plate", "Clay"),
				null, null);
		product(ctx, 3, 2, "Sac en cuir de Chouara", "Sac tanné et cousu à Fès.", ProductCategory.LEATHERWORK,
				List.of("cuir de chèvre"), "Tannage végétal aux tanneries de Chouara.",
				exported(sale(120_000, 5, 1_200, 40, 30, 15), "42022100", "Handmade leather handbag", "Goat leather"),
				null, assessed(ctx, ProductCategory.LEATHERWORK, MaterialSource.REGIONAL, EnergySource.FOSSIL,
						PackagingType.STANDARD, false, 60, 250.0));
		product(ctx, 4, 2, "Babouches brodées", "Babouches en cuir, broderie au fil de soie.", ProductCategory.LEATHERWORK,
				List.of("cuir", "soie"), null,
				exported(sale(45_000, 0, 600, 30, 20, 12), "64035999", "Embroidered leather slippers", "Leather"),
				null, null);
		product(ctx, 5, 3, "Tapis de Taznakht", "Tapis en laine, teintures naturelles au safran et au henné.",
				ProductCategory.CARPETS_RUGS, List.of("laine", "henné", "safran"), "Tissé à la main en six semaines.",
				sale(650_000, 2, 9_000, 120, 40, 40),
				workshop(60_000, 180, 4, "Une matinée au métier à tisser avec Khadija.", "Taznakht"),
				assessed(ctx, ProductCategory.CARPETS_RUGS, MaterialSource.LOCAL, EnergySource.SOLAR,
						PackagingType.ECO_FRIENDLY, true, 95, 15.0));
		ctx.insertIfAbsent(Collections.PRODUCTS, base(6, 3, "Coussin brodé", null, ProductCategory.TEXTILES, List.of("laine"),
				null)
			.append("status", "DRAFT")
			.append("sale", new Document("enabled", false).append("price", 9_000L).append("currency", "MAD")));
	}

	private static void product(SeedContext ctx, int n, int artisan, String name, String description,
			ProductCategory category, List<String> materials, String process, Document sale, Document workshop,
			Document sustainability) {
		ctx.insertIfAbsent(Collections.PRODUCTS, base(n, artisan, name, description, category, materials, process)
			.append("status", "PUBLISHED")
			.append("publishedAt", Date.from(PUBLISHED.plusSeconds(n * 3600L)))
			.append("sale", sale)
			.append("workshop", workshop)
			.append("sustainability", sustainability));
	}

	private static Document base(int n, int artisan, String name, String description, ProductCategory category,
			List<String> materials, String process) {
		return new Document("_id", SeedIds.of(SeedIds.PRODUCTS, n))
			.append("version", 0L)
			.append("artisanId", SeedIds.of(SeedIds.ARTISANS, artisan))
			.append("artisanEnabled", true)
			.append("name", name)
			.append("description", description)
			.append("category", category.name())
			.append("materials", materials)
			.append("manufacturingProcess", process)
			.append("images", List.of());
	}

	private static Document sale(long price, int stock, int grams, int l, int w, int h) {
		return new Document("enabled", true).append("price", price).append("currency", "MAD").append("stock", stock)
			.append("weightGrams", grams).append("lengthCm", l).append("widthCm", w).append("heightCm", h);
	}

	/** Artisans 1 and 2 ship abroad: their products have customs data (D-97). */
	private static Document exported(Document sale, String hsCode, String description, String material) {
		return sale.append("customs", new Document("hsCode", hsCode).append("description", description)
			.append("material", material).append("countryOfOrigin", "MA"));
	}

	private static Document workshop(long price, int minutes, int seats, String description, String city) {
		return new Document("enabled", true).append("pricePerPerson", price).append("currency", "MAD")
			.append("durationMinutes", minutes).append("maxParticipants", seats).append("minNoticeHours", 24)
			.append("description", description)
			.append("meetingAddress", new Document("fullName", "Atelier").append("phone", "+212 600 000 000")
				.append("line1", "Médina").append("city", city).append("countryCode", "MA"));
	}

	private static Document assessed(SeedContext ctx, ProductCategory category, MaterialSource source, EnergySource energy,
			PackagingType packaging, boolean naturalDyes, int localPercent, double distanceKm) {
		Sustainability.Materials m = new Sustainability.Materials(null, source, source, naturalDyes, false, true, 0,
				localPercent, null);
		Sustainability.Production p = new Sustainability.Production(ProductionType.HANDMADE, null, energy,
				energy == EnergySource.SOLAR, false, null, null, true);
		Sustainability.Logistics l = new Sustainability.Logistics(packaging, distanceKm, true, false);
		return ctx.toDocument(new Sustainability(m, p, l, SustainabilityEngine.compute(m, p, l, category, PUBLISHED)));
	}
}
