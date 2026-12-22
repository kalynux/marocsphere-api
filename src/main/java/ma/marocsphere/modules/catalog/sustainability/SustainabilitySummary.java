package ma.marocsphere.modules.catalog.sustainability;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.modules.catalog.sustainability.Sustainability.Badge;

/**
 * An artisan's totals over their assessed products, as the legacy
 * {@code artisan_sustainability_profile} had them. Computed when read, from the products
 * (D-52), so it is never out of date.
 */
public record SustainabilitySummary(
		int productsAssessed,
		double averageScore,
		Badge overallBadge,
		double totalCarbonSavedKg,
		double totalWaterSavedLiters,
		int ecoInnovationCount,
		int ecoFriendlyProducts,
		double totalEstimatedCo2,
		double avgCo2PerProduct,
		double localMaterialPercent,
		double recycledMaterialPercent,
		double renewableEnergyPercent) {

	public static SustainabilitySummary of(List<Sustainability> all) {
		int n = all.size();
		if (n == 0) {
			return new SustainabilitySummary(0, 0, Badge.NONE, 0, 0, 0, 0, 0, 0, 0, 0, 0);
		}
		double avgScore = all.stream().mapToDouble(s -> s.computed().score()).average().orElse(0);
		double carbonSaved = all.stream().mapToDouble(s -> SustainabilityEngine.carbonSaved(s.computed().carbonFootprintKg())).sum();
		double waterSaved = all.stream().mapToDouble(s -> SustainabilityEngine.waterSaved(s.computed().waterUsageLiters())).sum();
		int innovations = (int) all.stream()
			.filter(s -> s.materials().usesNaturalDyes() || s.materials().usesRecycledMaterials()
					|| s.materials().usesOrganicMaterials())
			.count();
		int ecoFriendly = (int) all.stream().filter(s -> s.computed().badge().ecoFriendly()).count();
		double totalCo2 = all.stream().mapToDouble(s -> s.computed().carbonFootprintKg()).sum();
		double local = Math.round(all.stream().mapToDouble(s -> orZero(s.materials().localSourcingPercent())).average().orElse(0));
		double recycled = Math.round(all.stream().mapToDouble(s -> orZero(s.materials().recycledMaterialPercent())).average().orElse(0));
		long renewable = all.stream().filter(s -> s.production().usesRenewableEnergy()).count();
		return new SustainabilitySummary(n, SustainabilityEngine.round1(avgScore), SustainabilityEngine.badge(avgScore),
				SustainabilityEngine.round1(carbonSaved), SustainabilityEngine.round1(waterSaved), innovations, ecoFriendly,
				SustainabilityEngine.round1(totalCo2), SustainabilityEngine.round1(totalCo2 / n), local, recycled,
				Math.round((double) renewable / n * 100.0));
	}

	/** How many assessed products hold each badge, every badge listed. */
	public static Map<Badge, Integer> badgeCounts(List<Sustainability> all) {
		Map<Badge, Integer> counts = new EnumMap<>(Badge.class);
		for (Badge b : Badge.values()) {
			counts.put(b, 0);
		}
		all.forEach(s -> counts.merge(s.computed().badge(), 1, Integer::sum));
		return counts;
	}

	private static double orZero(Integer v) {
		return v == null ? 0 : v;
	}
}
