package ma.marocsphere.core.common;

/**
 * What customs ask of a product that leaves Morocco (launch plan P2.2, D-97). On the product's
 * sale option, where it may be half filled in; copied on the order's items at checkout, then
 * given to the carrier for the commercial invoice.
 *
 * @param hsCode the code that classifies the goods, 6 to 10 digits, digits only
 * @param description what it is, in English
 * @param material the main material, in English
 * @param countryOfOrigin ISO 3166-1 alpha-2
 */
public record CustomsData(String hsCode, String description, String material, String countryOfOrigin) {

	/** Whether a parcel holding this product can cross a border. */
	public static boolean isComplete(CustomsData c) {
		return c != null && c.hsCode() != null && c.description() != null && c.material() != null
				&& c.countryOfOrigin() != null;
	}
}
