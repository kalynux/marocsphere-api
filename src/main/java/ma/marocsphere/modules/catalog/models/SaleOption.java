package ma.marocsphere.modules.catalog.models;

/**
 * ADR-002 D-1: the product can be ordered and shipped. {@code price} in MAD minor units.
 * Weight and the box size are what DHL prices on (D-6), so they are required to enable it.
 */
public record SaleOption(
		boolean enabled,
		Long price,
		String currency,
		Integer stock,
		Integer weightGrams,
		Integer lengthCm,
		Integer widthCm,
		Integer heightCm) {
}
