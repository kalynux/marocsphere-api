package ma.marocsphere.modules.artisans.models;

/**
 * What an artisan does (launch plan P4.3, D-92). A list of its own, not the product categories: a
 * craft is what a person does, a category is what is sold. Each app shows the code in the reader's
 * language. Never rename a code: it is stored, and the apps translate it.
 */
public enum Craft {
	CARPETS, WEAVING, EMBROIDERY, POTTERY, ZELLIGE, LEATHERWORK, JEWELRY, WOODWORK, METALWORK, BASKETRY,
	MUSICAL_INSTRUMENTS, COSMETICS, FOOD,
	/** None of the others: the artisan describes their work in the bio. */
	OTHER
}
