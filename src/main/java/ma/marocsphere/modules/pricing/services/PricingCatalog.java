package ma.marocsphere.modules.pricing.services;

import java.util.List;
import java.util.Optional;

/**
 * What the price predictions can be asked about (3.9, inventory #112, #113): the legacy lists,
 * which the prediction model was trained on. The values are sent to the pricing workflow as they
 * are, so they stay as the model knows them (French category names, English item names); the
 * dashboards translate them for display.
 */
public final class PricingCatalog {

	private PricingCatalog() {
	}

	public record Category(String name, List<String> items) {
	}

	public static final List<String> CITIES = List.of("Marrakech", "Agadir", "F\u00e8s", "Rabat", "Casablanca",
			"Essaouira", "Tanger", "Chefchaouen", "Ouarzazate", "Mekn\u00e8s", "K\u00e9nitra", "T\u00e9touan", "Nador",
			"Oujda", "B\u00e9ni Mellal", "Safi", "El Jadida", "Ifrane", "Midelt", "Errachidia", "Tinghir", "Goulmima",
			"Taroudant", "Tiznit", "Sidi Ifni", "Merzouga", "Zagora", "Dakhla", "La\u00e2youne");

	public static final List<Category> CATEGORIES = List.of(
			new Category("Restauration",
					List.of("Meal, Inexpensive Restaurant", "Meal for 2, Mid-range Restaurant, Three-course")),
			new Category("Hebergement", List.of("Hotel (3 stars)", "Hotel (5 stars)")),
			new Category("Transport", List.of("Taxi Start", "Taxi 1km")),
			new Category("Tourisme & Loisirs", List.of("Entrance Fee")),
			new Category("Shopping", List.of("Local Crafts")));

	public static final List<String> TIERS = List.of("Standard", "Luxury");

	public static Optional<Category> category(String name) {
		return CATEGORIES.stream().filter(c -> c.name().equals(name)).findFirst();
	}
}
