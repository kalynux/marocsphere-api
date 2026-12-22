package ma.marocsphere.modules.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.EnergySource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.MaterialSource;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.PackagingType;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.ProductionType;

/** {@code PUT /api/artisan/products/{id}/sustainability}: the questionnaire, create or replace. */
public record SustainabilityRequest(
		@NotNull(message = "materials is required") @Valid Materials materials,
		@NotNull(message = "production is required") @Valid Production production,
		@NotNull(message = "logistics is required") @Valid Logistics logistics) {

	public record Materials(
			@Size(max = 80, message = "Main material is at most 80 characters") String mainMaterial,
			@NotNull(message = "rawMaterialSource is required") MaterialSource rawMaterialSource,
			MaterialSource materialSource,
			Boolean usesNaturalDyes,
			Boolean usesRecycledMaterials,
			Boolean usesOrganicMaterials,
			@Min(value = 0, message = "A percentage is 0 to 100") @Max(value = 100, message = "A percentage is 0 to 100") Integer recycledMaterialPercent,
			@Min(value = 0, message = "A percentage is 0 to 100") @Max(value = 100, message = "A percentage is 0 to 100") Integer localSourcingPercent,
			@DecimalMin(value = "0", message = "Weight cannot be negative") @DecimalMax(value = "1000", message = "Weight is at most 1000 kg") Double productWeightKg) {

		Sustainability.Materials toModel() {
			return new Sustainability.Materials(blankToNull(mainMaterial), rawMaterialSource,
					materialSource == null ? MaterialSource.LOCAL : materialSource, yes(usesNaturalDyes),
					yes(usesRecycledMaterials), yes(usesOrganicMaterials), recycledMaterialPercent, localSourcingPercent,
					productWeightKg);
		}
	}

	public record Production(
			ProductionType productionType,
			@DecimalMin(value = "0", message = "Hours cannot be negative") @DecimalMax(value = "10000", message = "Hours is at most 10000") Double productionHours,
			@NotNull(message = "energySource is required") EnergySource energySource,
			Boolean usesRenewableEnergy,
			Boolean waterRecycling,
			@DecimalMin(value = "0", message = "Water cannot be negative") @DecimalMax(value = "1000000", message = "Water is at most 1000000 litres") Double waterUsageLiters,
			@Min(value = 0, message = "A percentage is 0 to 100") @Max(value = 100, message = "A percentage is 0 to 100") Integer wasteRecycledPercent,
			Boolean recyclesWaste) {

		Sustainability.Production toModel() {
			return new Sustainability.Production(productionType == null ? ProductionType.HANDMADE : productionType,
					productionHours, energySource, yes(usesRenewableEnergy), yes(waterRecycling), waterUsageLiters,
					wasteRecycledPercent, yes(recyclesWaste));
		}
	}

	public record Logistics(
			@NotNull(message = "packagingType is required") PackagingType packagingType,
			@DecimalMin(value = "0", message = "Distance cannot be negative") @DecimalMax(value = "50000", message = "Distance is at most 50000 km") Double transportDistanceKm,
			Boolean usesLocalSuppliers,
			Boolean usesRecycledMaterialsPractice) {

		Sustainability.Logistics toModel() {
			return new Sustainability.Logistics(packagingType, transportDistanceKm, yes(usesLocalSuppliers),
					yes(usesRecycledMaterialsPractice));
		}
	}

	public Sustainability.Materials materialsModel() {
		return materials.toModel();
	}

	public Sustainability.Production productionModel() {
		return production.toModel();
	}

	public Sustainability.Logistics logisticsModel() {
		return logistics.toModel();
	}

	private static boolean yes(Boolean b) {
		return Boolean.TRUE.equals(b);
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
