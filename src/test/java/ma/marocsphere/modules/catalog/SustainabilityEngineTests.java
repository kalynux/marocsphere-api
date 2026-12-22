package ma.marocsphere.modules.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Badge;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Computed;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.EnergySource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.MaterialSource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.PackagingType;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.ProductionType;
import ma.marocsphere.modules.catalog.sustainability.SustainabilityEngine;
import ma.marocsphere.modules.catalog.sustainability.SustainabilitySummary;
import org.junit.jupiter.api.Test;

/** The ported legacy weights, worked out by hand from {@code SustainabilityEngineImpl}. */
class SustainabilityEngineTests {

	static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

	static Sustainability.Materials materials(MaterialSource source, boolean dyes, boolean recycled, boolean organic,
			Integer recycledPct, Integer localPct) {
		return new Sustainability.Materials("wool", source, source, dyes, recycled, organic, recycledPct, localPct, null);
	}

	static Sustainability.Production production(EnergySource energy, boolean renewable, boolean water, boolean waste) {
		return new Sustainability.Production(ProductionType.HANDMADE, null, energy, renewable, water, null, null, waste);
	}

	@Test
	void aVeryGreenRugScoresAsLegacyDid() {
		// LOCAL 25 + dyes 8 + organic 8 + ECO_FRIENDLY 12 + SOLAR 10 + local 95 % → 14.25
		// + renewable 3 + recycles waste 3 + local suppliers 4 = 87.25 → 87.3
		Computed c = SustainabilityEngine.compute(materials(MaterialSource.LOCAL, true, false, true, 0, 95),
				production(EnergySource.SOLAR, true, false, true),
				new Sustainability.Logistics(PackagingType.ECO_FRIENDLY, 15.0, true, false), ProductCategory.CARPETS_RUGS, NOW);
		assertThat(c.score()).isEqualTo(87.3);
		assertThat(c.badge()).isEqualTo(Badge.MASTER_ARTISAN);
		// Base 12 (rugs are not in legacy's list); LOCAL .25 + organic .08 + renewable .15 → 12 × .52
		assertThat(c.carbonFootprintKg()).isEqualTo(6.2);
		// Base 850; dyes .20 + LOCAL .10 → 850 × .70
		assertThat(c.waterUsageLiters()).isEqualTo(595.0);
		assertThat(c.materialCo2()).isEqualTo(3.6);
		assertThat(c.productionCo2()).isEqualTo(2.0);
		assertThat(c.transportCo2()).isEqualTo(0.0);
		assertThat(c.packagingCo2()).isEqualTo(0.4);
		assertThat(c.assessedAt()).isEqualTo(NOW);
	}

	@Test
	void theCategoryMovesTheEstimatesNotTheScore() {
		var m = materials(MaterialSource.NATIONAL, false, false, false, null, null);
		var p = production(EnergySource.FOSSIL, false, false, false);
		var l = new Sustainability.Logistics(PackagingType.PLASTIC_HEAVY, null, false, false);
		Computed textiles = SustainabilityEngine.compute(m, p, l, ProductCategory.TEXTILES, NOW);
		Computed spices = SustainabilityEngine.compute(m, p, l, ProductCategory.FOOD_SPICES, NOW);
		assertThat(textiles.score()).isEqualTo(10.0).isEqualTo(spices.score());
		assertThat(textiles.badge()).isEqualTo(Badge.NONE);
		assertThat(textiles.carbonFootprintKg()).isEqualTo(14.0);
		assertThat(spices.carbonFootprintKg()).isEqualTo(4.0);
		assertThat(textiles.waterUsageLiters()).isEqualTo(1200.0);
		assertThat(spices.waterUsageLiters()).isEqualTo(200.0);
		assertThat(textiles.packagingCo2()).isEqualTo(2.1);
	}

	@Test
	void theArtisansWaterFigureWinsOverTheEstimate() {
		var p = new Sustainability.Production(ProductionType.HANDMADE, 3.0, EnergySource.MIXED, false, false, 42.0, 10,
				false);
		Computed c = SustainabilityEngine.compute(materials(MaterialSource.LOCAL, false, false, false, null, null), p,
				new Sustainability.Logistics(PackagingType.STANDARD, null, false, false), ProductCategory.JEWELRY, NOW);
		assertThat(c.waterUsageLiters()).isEqualTo(42.0);
	}

	@Test
	void internationalMaterialsWeighOnTransport() {
		var l = new Sustainability.Logistics(PackagingType.STANDARD, null, false, false);
		var p = production(EnergySource.MIXED, false, false, false);
		// 100 km by default × 0.00015 × 1.8
		assertThat(SustainabilityEngine.compute(materials(MaterialSource.INTERNATIONAL, false, false, false, null, null), p, l,
				ProductCategory.OTHER, NOW).transportCo2()).isEqualTo(0.03);
		assertThat(SustainabilityEngine.compute(materials(MaterialSource.LOCAL, false, false, false, null, null), p, l,
				ProductCategory.OTHER, NOW).transportCo2()).isEqualTo(0.01);
	}

	@Test
	void badgesHaveTheLegacyThresholds() {
		assertThat(SustainabilityEngine.badge(14.9)).isEqualTo(Badge.NONE);
		assertThat(SustainabilityEngine.badge(15)).isEqualTo(Badge.BRONZE);
		assertThat(SustainabilityEngine.badge(30)).isEqualTo(Badge.SILVER);
		assertThat(SustainabilityEngine.badge(50)).isEqualTo(Badge.GOLD);
		assertThat(SustainabilityEngine.badge(70)).isEqualTo(Badge.PLATINUM);
		assertThat(SustainabilityEngine.badge(85)).isEqualTo(Badge.MASTER_ARTISAN);
	}

	@Test
	void theSummaryAddsUpTheProducts() {
		var green = new Sustainability(materials(MaterialSource.LOCAL, true, false, true, 20, 90),
				production(EnergySource.SOLAR, true, true, true),
				new Sustainability.Logistics(PackagingType.ECO_FRIENDLY, 10.0, true, false), null);
		var plain = new Sustainability(materials(MaterialSource.UNKNOWN, false, false, false, null, 10),
				production(EnergySource.FOSSIL, false, false, false),
				new Sustainability.Logistics(PackagingType.STANDARD, null, false, false), null);
		List<Sustainability> all = List.of(green, plain).stream()
			.map(s -> new Sustainability(s.materials(), s.production(), s.logistics(),
					SustainabilityEngine.compute(s.materials(), s.production(), s.logistics(), ProductCategory.TEXTILES, NOW)))
			.toList();
		SustainabilitySummary sum = SustainabilitySummary.of(all);
		double a = all.get(0).computed().score();
		double b = all.get(1).computed().score();
		assertThat(sum.productsAssessed()).isEqualTo(2);
		assertThat(sum.averageScore()).isEqualTo(Math.round((a + b) / 2 * 10) / 10.0);
		assertThat(sum.ecoInnovationCount()).isEqualTo(1);
		assertThat(sum.localMaterialPercent()).isEqualTo(50);
		assertThat(sum.renewableEnergyPercent()).isEqualTo(50);
		assertThat(sum.totalCarbonSavedKg()).isGreaterThan(0);
		assertThat(SustainabilitySummary.badgeCounts(all)).containsEntry(all.get(0).computed().badge(), 1)
			.hasSize(Badge.values().length);
		assertThat(SustainabilitySummary.of(List.of()).overallBadge()).isEqualTo(Badge.NONE);
	}
}
