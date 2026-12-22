package ma.marocsphere.modules.catalog.sustainability;

import java.time.Instant;

import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Badge;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Computed;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Logistics;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.MaterialSource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Materials;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Production;

/**
 * The legacy {@code SustainabilityEngineImpl}, ported weight for weight so scores do not move.
 * One change (D-52): the transport estimate's {@code IMPORTED} case could never match (the enum
 * has {@code INTERNATIONAL}), so it is now the {@code INTERNATIONAL} case.
 */
public final class SustainabilityEngine {

	/** What a comparable mass-produced item is assumed to emit and use: the "saved" baseline. */
	public static final double BASELINE_CARBON_KG = 12.0;

	public static final double BASELINE_WATER_LITERS = 850.0;

	private SustainabilityEngine() {
	}

	public static Computed compute(Materials m, Production p, Logistics l, ProductCategory category, Instant now) {
		double score = score(m, p, l);
		double water = p.waterUsageLiters() != null ? p.waterUsageLiters() : estimateWater(m, p, category);
		return new Computed(score, badge(score), estimateCarbon(m, p, category), water, materialCo2(m, category),
				productionCo2(p, category), transportCo2(m, l), packagingCo2(l, category), now);
	}

	/** 0–100, one decimal. */
	static double score(Materials m, Production p, Logistics l) {
		double score = switch (m.rawMaterialSource() == null ? MaterialSource.UNKNOWN : m.rawMaterialSource()) {
			case LOCAL -> 25.0;
			case REGIONAL -> 18.0;
			case NATIONAL -> 10.0;
			case INTERNATIONAL -> 2.0;
			case UNKNOWN -> 0.0;
		};
		if (m.usesNaturalDyes()) {
			score += 8.0;
		}
		if (m.usesRecycledMaterials()) {
			score += 10.0;
		}
		if (m.usesOrganicMaterials()) {
			score += 8.0;
		}
		score += switch (l.packagingType()) {
			case ECO_FRIENDLY -> 12.0;
			case RECYCLED -> 8.0;
			case STANDARD -> 4.0;
			case PLASTIC_HEAVY -> 0.0;
		};
		score += switch (p.energySource()) {
			case SOLAR -> 10.0;
			case WIND -> 9.0;
			case HYDRO -> 8.0;
			case MIXED -> 4.0;
			case FOSSIL -> 0.0;
		};
		if (p.waterRecycling()) {
			score += 5.0;
		}
		score += Math.min(15.0, orZero(m.localSourcingPercent()) * 0.15);
		if (p.usesRenewableEnergy()) {
			score += 3.0;
		}
		if (p.recyclesWaste()) {
			score += 3.0;
		}
		if (l.usesLocalSuppliers()) {
			score += 4.0;
		}
		score += Math.min(5.0, orZero(m.recycledMaterialPercent()) * 0.05);
		return Math.min(100.0, round1(score));
	}

	public static Badge badge(double score) {
		if (score >= 85.0) {
			return Badge.MASTER_ARTISAN;
		}
		if (score >= 70.0) {
			return Badge.PLATINUM;
		}
		if (score >= 50.0) {
			return Badge.GOLD;
		}
		if (score >= 30.0) {
			return Badge.SILVER;
		}
		if (score >= 15.0) {
			return Badge.BRONZE;
		}
		return Badge.NONE;
	}

	static double estimateCarbon(Materials m, Production p, ProductCategory category) {
		double reduction = 0.0;
		if (m.rawMaterialSource() == MaterialSource.LOCAL) {
			reduction += 0.25;
		}
		if (m.rawMaterialSource() == MaterialSource.REGIONAL) {
			reduction += 0.12;
		}
		if (m.usesRecycledMaterials()) {
			reduction += 0.12;
		}
		if (m.usesOrganicMaterials()) {
			reduction += 0.08;
		}
		if (p.usesRenewableEnergy()) {
			reduction += 0.15;
		}
		else {
			reduction += switch (p.energySource()) {
				case SOLAR -> 0.20;
				case WIND -> 0.18;
				case HYDRO -> 0.12;
				case MIXED -> 0.04;
				case FOSSIL -> 0.0;
			};
		}
		if (p.waterRecycling()) {
			reduction += 0.04;
		}
		return round1(baseCarbon(category) * (1.0 - Math.min(0.80, reduction)));
	}

	static double estimateWater(Materials m, Production p, ProductCategory category) {
		double base = switch (category == null ? ProductCategory.OTHER : category) {
			case TEXTILES -> 1200.0;
			case HOME_DECOR -> 600.0;
			case BEAUTY_WELLNESS -> 400.0;
			case JEWELRY -> 300.0;
			case FOOD_SPICES -> 200.0;
			default -> BASELINE_WATER_LITERS;
		};
		double reduction = 0.0;
		if (p.waterRecycling()) {
			reduction += 0.40;
		}
		if (m.usesNaturalDyes()) {
			reduction += 0.20;
		}
		if (m.rawMaterialSource() == MaterialSource.LOCAL) {
			reduction += 0.10;
		}
		return round1(base * (1.0 - Math.min(0.70, reduction)));
	}

	static double materialCo2(Materials m, ProductCategory category) {
		double reduction = 0.0;
		if (m.rawMaterialSource() == MaterialSource.LOCAL) {
			reduction += 0.30;
		}
		if (m.rawMaterialSource() == MaterialSource.REGIONAL) {
			reduction += 0.15;
		}
		if (m.usesRecycledMaterials()) {
			reduction += 0.20;
		}
		if (m.usesOrganicMaterials()) {
			reduction += 0.10;
		}
		reduction += Math.min(0.25, orZero(m.recycledMaterialPercent()) * 0.0025);
		return round1(baseCarbon(category) * 0.50 * (1.0 - Math.min(0.75, reduction)));
	}

	static double productionCo2(Production p, ProductCategory category) {
		double reduction = switch (p.energySource()) {
			case SOLAR -> 0.35;
			case WIND -> 0.30;
			case HYDRO -> 0.25;
			case MIXED -> 0.08;
			case FOSSIL -> 0.0;
		};
		if (p.waterRecycling()) {
			reduction += 0.05;
		}
		if (p.usesRenewableEnergy()) {
			reduction += 0.10;
		}
		return round1(baseCarbon(category) * 0.30 * (1.0 - Math.min(0.70, reduction)));
	}

	/** Two decimals. No distance given: 100 km, as legacy assumed. */
	static double transportCo2(Materials m, Logistics l) {
		double distance = l.transportDistanceKm() != null ? l.transportDistanceKm() : 100.0;
		double total = distance * 0.00015;
		total *= switch (m.materialSource() == null ? MaterialSource.LOCAL : m.materialSource()) {
			case LOCAL -> 0.5;
			case REGIONAL -> 0.8;
			case INTERNATIONAL -> 1.8;
			case NATIONAL, UNKNOWN -> 1.0;
		};
		return Math.round(total * 100.0) / 100.0;
	}

	static double packagingCo2(Logistics l, ProductCategory category) {
		double base = baseCarbon(category) * 0.10;
		return round1(base * switch (l.packagingType()) {
			case ECO_FRIENDLY -> 0.3;
			case RECYCLED -> 0.5;
			case STANDARD -> 1.0;
			case PLASTIC_HEAVY -> 1.5;
		});
	}

	public static double carbonSaved(double carbonFootprintKg) {
		return Math.max(0, round1(BASELINE_CARBON_KG - carbonFootprintKg));
	}

	public static double waterSaved(double waterUsageLiters) {
		return Math.max(0, round1(BASELINE_WATER_LITERS - waterUsageLiters));
	}

	private static double baseCarbon(ProductCategory category) {
		return switch (category == null ? ProductCategory.OTHER : category) {
			case TEXTILES -> 14.0;
			case HOME_DECOR -> 10.0;
			case BEAUTY_WELLNESS -> 6.0;
			case JEWELRY -> 8.0;
			case FOOD_SPICES -> 4.0;
			default -> BASELINE_CARBON_KG;
		};
	}

	static double round1(double v) {
		return Math.round(v * 10.0) / 10.0;
	}

	private static double orZero(Integer v) {
		return v == null ? 0 : v;
	}
}
