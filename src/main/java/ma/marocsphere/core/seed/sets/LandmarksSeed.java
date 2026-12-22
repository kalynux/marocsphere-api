package ma.marocsphere.core.seed.sets;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.landmarks.models.PriceCategory;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * Ten well-known Moroccan landmarks for the client map (ADR-001 § 12): GeoJSON points, entry fee
 * in MAD minor units. ⚠ Coordinates and fees are APPROXIMATE, good enough for development and
 * nothing more. Real data comes through the admin CSV import (inventory #100).
 */
@Component
public class LandmarksSeed implements SeedSet {

	@Override
	public String id() {
		return "03-landmarks";
	}

	@Override
	public void apply(SeedContext ctx) {
		landmark(ctx, 1, "Place Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, true,
				"Médiévale", "La place centrale de la médina, conteurs et marchés le soir.");
		landmark(ctx, 2, "Mosquée Koutoubia", "MOSQUE", "Marrakech", 31.6237, -7.9937, 0, true,
				"Almohade (XIIe s.)", "Le minaret emblématique de Marrakech, visible de toute la ville.");
		landmark(ctx, 3, "Palais de la Bahia", "PALACE", "Marrakech", 31.6216, -7.9831, 10_000, true,
				"Alaouite (XIXe s.)", "Palais aux jardins et plafonds de cèdre peints.");
		landmark(ctx, 4, "Jardin Majorelle", "GARDEN", "Marrakech", 31.6417, -8.0033, 17_000, false,
				"XXe siècle", "Jardin botanique et villa bleue Majorelle.");
		landmark(ctx, 5, "Mosquée Hassan II", "MOSQUE", "Casablanca", 33.6084, -7.6326, 14_000, false,
				"XXe siècle", "Une des plus grandes mosquées du monde, ouverte aux visites guidées.");
		landmark(ctx, 6, "Tour Hassan", "MONUMENT", "Rabat", 34.0240, -6.8227, 0, true,
				"Almohade (XIIe s.)", "Minaret inachevé face au mausolée Mohammed V.");
		landmark(ctx, 7, "Université Al Quaraouiyine", "MONUMENT", "Fès", 34.0646, -4.9733, 0, true,
				"Idrisside (IXe s.)", "Au cœur de Fès el-Bali, l'une des plus anciennes universités du monde.");
		landmark(ctx, 8, "Ksar d'Aït-Ben-Haddou", "ARCHAEOLOGICAL_SITE", "Ouarzazate", 31.0472, -7.1295, 0, true,
				"XVIIe siècle", "Ksar en terre crue au bord de l'oued Ounila.");
		landmark(ctx, 9, "Site archéologique de Volubilis", "ARCHAEOLOGICAL_SITE", "Meknès", 34.0740, -5.5546,
				7_000, true, "Romaine (IIIe s. av. J.-C.)", "Ruines romaines et mosaïques au pied du Zerhoun.");
		landmark(ctx, 10, "Médina de Chefchaouen", "MEDINA", "Chefchaouen", 35.1688, -5.2636, 0, false,
				"XVe siècle", "La médina bleue du Rif.");
	}

	private static void landmark(SeedContext ctx, int n, String name, String category, String zone, double lat,
			double lng, long entryFee, boolean unesco, String period, String description) {
		ctx.insertIfAbsent(Collections.LANDMARKS, new Document("_id", SeedIds.of(SeedIds.LANDMARKS, n))
			.append("version", 0L)
			.append("name", name)
			.append("nameKey", NameKey.of(name))
			.append("description", description)
			.append("category", category)
			.append("zone", zone)
			.append("zoneKey", NameKey.of(zone))
			// GeoJSON order is [longitude, latitude].
			.append("location", new Document("type", "Point").append("coordinates", List.of(lng, lat)))
			.append("entryFee", entryFee)
			.append("currency", "MAD")
			.append("priceCategory", PriceCategory.of(entryFee).name())
			.append("unesco", unesco)
			.append("historicalPeriod", period)
			.append("architecturalNotes", null)
			.append("intangibleHeritage", null));
	}
}
