package ma.marocsphere.modules.artisans.dto;

import java.util.List;

import ma.marocsphere.core.common.FilterChoice;

/** What the public list of artisans can be filtered by (P2.8, D-88). */
public record ArtisanFilters(List<FilterChoice> cities, List<FilterChoice> crafts,
		List<CooperativeChoice> cooperatives) {

	/** The filter takes the {@code id}. */
	public record CooperativeChoice(String id, String name, long count) {
	}
}
