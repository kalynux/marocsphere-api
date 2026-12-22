package ma.marocsphere.modules.catalog.sustainability;

import java.time.Instant;

/**
 * A product's sustainability assessment (ADR-001 § 8a): what the artisan answered, grouped as
 * the form is, and what the API computed from it. The legacy pairs {@code rawMaterialSource} /
 * {@code materialSource} and {@code usesRecycledMaterials} / {@code usesRecycledMaterialsPractice}
 * are kept as they were (D-52): the score reads the first of each, the transport estimate the
 * second.
 */
public record Sustainability(Materials materials, Production production, Logistics logistics, Computed computed) {

	public enum MaterialSource {
		LOCAL, REGIONAL, NATIONAL, INTERNATIONAL, UNKNOWN
	}

	public enum EnergySource {
		SOLAR, WIND, HYDRO, MIXED, FOSSIL
	}

	public enum PackagingType {
		ECO_FRIENDLY, RECYCLED, STANDARD, PLASTIC_HEAVY
	}

	public enum ProductionType {
		HANDMADE, MIXED, MACHINE_ASSISTED
	}

	public enum Badge {
		NONE, BRONZE, SILVER, GOLD, PLATINUM, MASTER_ARTISAN;

		/** GOLD and above: what the dashboards count as "eco-friendly". */
		public boolean ecoFriendly() {
			return this == GOLD || this == PLATINUM || this == MASTER_ARTISAN;
		}
	}

	public record Materials(
			String mainMaterial,
			MaterialSource rawMaterialSource,
			MaterialSource materialSource,
			boolean usesNaturalDyes,
			boolean usesRecycledMaterials,
			boolean usesOrganicMaterials,
			Integer recycledMaterialPercent,
			Integer localSourcingPercent,
			Double productWeightKg) {
	}

	public record Production(
			ProductionType productionType,
			Double productionHours,
			EnergySource energySource,
			boolean usesRenewableEnergy,
			boolean waterRecycling,
			Double waterUsageLiters,
			Integer wasteRecycledPercent,
			boolean recyclesWaste) {
	}

	public record Logistics(
			PackagingType packagingType,
			Double transportDistanceKm,
			boolean usesLocalSuppliers,
			boolean usesRecycledMaterialsPractice) {
	}

	/**
	 * Never sent by the form. {@code waterUsageLiters} is the artisan's figure when given,
	 * otherwise the estimate.
	 */
	public record Computed(
			double score,
			Badge badge,
			double carbonFootprintKg,
			double waterUsageLiters,
			double materialCo2,
			double productionCo2,
			double transportCo2,
			double packagingCo2,
			Instant assessedAt) {
	}
}
