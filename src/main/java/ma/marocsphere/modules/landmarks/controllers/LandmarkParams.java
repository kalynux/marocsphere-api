package ma.marocsphere.modules.landmarks.controllers;

import java.util.Locale;

import ma.marocsphere.modules.landmarks.models.LandmarkCategory;
import ma.marocsphere.modules.landmarks.services.LandmarkService.Filter;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Sort;

/** The query parameters the public and admin landmark lists share. */
final class LandmarkParams {

	private LandmarkParams() {
	}

	/** {@code near}: {@code "latitude,longitude"}; {@code radiusKm} only with it. */
	static Filter filter(String q, LandmarkCategory category, String zone, Boolean unesco, String near,
			Double radiusKm) {
		double[] point = null;
		if (near != null && !near.isBlank()) {
			String[] parts = near.split(",");
			try {
				if (parts.length != 2) {
					throw new NumberFormatException();
				}
				point = new double[] { Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()) };
			}
			catch (NumberFormatException ex) {
				throw UserService.invalidField("near", "near is \"latitude,longitude\", e.g. 31.6258,-7.9891");
			}
			if (Math.abs(point[0]) > 90 || Math.abs(point[1]) > 180) {
				throw UserService.invalidField("near", "latitude is -90 to 90, longitude -180 to 180");
			}
		}
		if (radiusKm != null && point == null) {
			throw UserService.invalidField("radiusKm", "radiusKm goes with near");
		}
		double radius = radiusKm == null ? Filter.DEFAULT_RADIUS_KM : radiusKm;
		if (radius <= 0 || radius > Filter.MAX_RADIUS_KM) {
			throw UserService.invalidField("radiusKm", "radiusKm is more than 0 and at most " + (int) Filter.MAX_RADIUS_KM);
		}
		return new Filter(q, category, zone, unesco, point, radius);
	}

	static boolean byRelevance(String q, String sort) {
		return sort == null && q != null && !q.isBlank();
	}

	/** {@code name} (default) or {@code newest}. */
	static Sort sortOf(String sort) {
		String s = sort == null ? "name" : sort.toLowerCase(Locale.ROOT);
		return switch (s) {
			case "name" -> Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("id"));
			case "newest" -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
			default -> throw UserService.invalidField("sort", "sort is name or newest");
		};
	}
}
