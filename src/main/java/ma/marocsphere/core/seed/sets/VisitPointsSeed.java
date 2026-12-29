package ma.marocsphere.core.seed.sets;

import java.util.List;

import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.springframework.stereotype.Component;

/**
 * Where a preview's guides meet travellers and where its artisans work, so the map and the AI engine have something to
 * lead to. The partners are invented; the points are public places of their city, APPROXIMATE, nobody's address.
 *
 * <p>Only the seeded partners without a point get one: a preview seeded before D-204 is completed, and a point moved in
 * the dashboard stays where it was put. One removed there comes back with the next run.
 */
@Component
public class VisitPointsSeed implements SeedSet {

	private static final String WORKSHOP_HOURS = "Lundi au samedi, 9h30-13h et 15h-18h30";

	record At(int n, double latitude, double longitude, String directions) {
	}

	static final List<At> GUIDES = List.of(
			new At(1, 31.6258, -7.9891, "Place Jemaa el-Fna, devant la poste"),
			new At(2, 34.0617, -4.9840, "Devant Bab Boujloud, la porte bleue"),
			new At(101, 31.6216, -7.9831, "Entrée du palais de la Bahia"),
			new At(102, 31.6312, -8.0000, "Place de la Liberté, près de la fontaine"),
			new At(103, 34.0644, -4.9730, "Place Seffarine, sous le grand arbre"),
			new At(104, 34.0308, -6.8358, "Devant la grande porte des Oudayas"),
			new At(105, 33.5903, -7.6195, "Place Mohammed V, côté fontaine"),
			new At(106, 33.8927, -5.5651, "Devant Bab Mansour"),
			new At(107, 31.5122, -9.7722, "Place Moulay Hassan, côté port"),
			new At(108, 35.7843, -5.8130, "Grand Socco, près de la fontaine"),
			new At(109, 35.1688, -5.2628, "Place Outa el-Hammam, devant la kasbah"),
			new At(110, 30.9202, -6.9003, "Entrée de la kasbah Taourirt"),
			new At(111, 31.1330, -4.0190, "Hassilabied, à l'entrée des dunes"),
			new At(112, 30.4220, -9.6170, "Entrée de la marina"),
			new At(113, 33.5270, -5.1080, "Près du lion de pierre"),
			new At(114, 31.5880, -5.5920, "Entrée des gorges du Todgha"),
			new At(115, 30.3310, -5.8380, "Place centrale de Zagora"),
			new At(116, 35.5710, -5.3680, "Place Hassan II"));

	static final List<At> ARTISANS = List.of(
			new At(1, 32.3022, -9.2366, "Colline des Potiers, atelier au four rond"),
			new At(2, 34.0660, -4.9716, "Près des tanneries de Chouara, porte en bois clouté"),
			new At(3, 30.5770, -7.2030, "Près du souk aux tapis"),
			new At(101, 31.5140, -9.7705, "Sous les remparts, côté ateliers de thuya"),
			new At(102, 34.0643, -4.9728, "Place Seffarine, au son des marteaux"),
			new At(103, 34.0590, -4.9560, "Quartier des potiers, Aïn Nokbi"),
			new At(104, 31.6305, -7.9870, "Souk des bijoutiers"),
			new At(105, 31.6327, -7.9790, "Près de Bab Debbagh, porte bleue"),
			new At(106, 30.4110, -9.5780, "Souk El Had, côté artisanat"),
			new At(107, 35.1700, -5.2612, "Ruelle bleue au-dessus de la place"),
			new At(108, 34.0290, -6.8330, "Rue des Consuls"),
			new At(109, 30.2600, -5.6800, "Tamegroute, atelier près des fours"),
			new At(110, 35.5705, -5.3655, "Médina de Tétouan, près de l'école d'artisanat"));

	@Override
	public String id() {
		return "15-visit-points";
	}

	@Override
	public void apply(SeedContext ctx) {
		if (ctx.staff()) {
			return; // a laptop or a test: the partners start without a point, as in real life
		}
		GUIDES.forEach(at -> put(ctx, Collections.GUIDES, SeedIds.GUIDES, at, null));
		ARTISANS.forEach(at -> put(ctx, Collections.ARTISANS, SeedIds.ARTISANS, at, WORKSHOP_HOURS));
	}

	private static void put(SeedContext ctx, String collection, int group, At at, String hours) {
		ctx.setIfAbsent(collection, SeedIds.of(group, at.n()), "visitPoint", ctx.toDocument(
				new VisitPoint(at.latitude(), at.longitude(), at.directions(), hours, ctx.now().toInstant())));
	}
}
