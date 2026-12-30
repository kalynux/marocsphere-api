package ma.marocsphere.modules.assistant.services;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ma.marocsphere.config.CommunityProperties;
import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.assistant.dto.AssistantDtos;
import ma.marocsphere.modules.community.services.InterestGroupService;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.landmarks.services.LandmarkService;
import ma.marocsphere.modules.passports.services.PassportService;
import ma.marocsphere.modules.trips.services.TripService;
import org.springframework.stereotype.Component;

/**
 * What the site can open from the assistant's replies (D-210), read through the modules that own it each time: what left
 * the site leaves the old replies too, and so does the community while it is off.
 */
@Component
public class AssistantLinks {

	private static final Set<String> COMMUNITY_PAGES = Set.of("COMMUNITY", "POSTS", "TRAVEL_GROUPS");

	private final LandmarkService landmarks;
	private final ExperienceService experiences;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final CooperativeService cooperatives;
	private final InterestGroupService groups;
	private final DepartureService departures;
	private final TripService trips;
	private final PassportService passports;
	private final CommunityProperties community;

	public AssistantLinks(LandmarkService landmarks, ExperienceService experiences, ArtisanService artisans,
			GuideService guides, CooperativeService cooperatives, InterestGroupService groups,
			DepartureService departures, TripService trips, PassportService passports, CommunityProperties community) {
		this.landmarks = landmarks;
		this.experiences = experiences;
		this.artisans = artisans;
		this.guides = guides;
		this.cooperatives = cooperatives;
		this.groups = groups;
		this.departures = departures;
		this.trips = trips;
		this.passports = passports;
		this.community = community;
	}

	/** One lookup per kind. A link that cannot be opened now is not in the answer. */
	Map<AiClient.Link, AssistantDtos.LinkView> views(Collection<AiClient.Link> links) {
		Map<String, Set<String>> ids = links.stream()
			.collect(Collectors.groupingBy(AiClient.Link::kind,
					Collectors.mapping(AiClient.Link::refId, Collectors.toSet())));
		Map<AiClient.Link, AssistantDtos.LinkView> found = new HashMap<>();
		ids.forEach((kind, wanted) -> of(kind, wanted)
			.forEach(v -> found.put(new AiClient.Link(v.kind(), v.refId()), v)));
		return found;
	}

	private List<AssistantDtos.LinkView> of(String kind, Set<String> ids) {
		return switch (kind) {
			case "LANDMARK" -> landmarks.findByIds(ids).values().stream()
				.map(l -> item(kind, l.getId(), l.getName(), l.getZone()))
				.toList();
			case "EXPERIENCE" -> experiences.publicByIds(ids).stream()
				.map(e -> item(kind, e.getId(), e.getTitle(), e.getCity()))
				.toList();
			case "ARTISAN" -> artisans.publicProfiles(ids).values().stream()
				.map(a -> item(kind, a.id(), name(a.firstName(), a.lastName()), a.city()))
				.toList();
			case "GUIDE" -> guides.publicProfiles(ids).values().stream()
				.map(g -> item(kind, g.id(), name(g.firstName(), g.lastName()), g.city()))
				.toList();
			case "COOPERATIVE" -> cooperatives.findByIds(ids).values().stream()
				.filter(Cooperative::isPublished)
				.map(c -> item(kind, c.getId(), c.getName(), c.getCity()))
				.toList();
			case "GROUP" -> community.isOff() ? List.of() : groups.openRefs(ids).values().stream()
				.map(g -> new AssistantDtos.LinkView(kind, g.id(), null, null, g))
				.toList();
			case "DEPARTURE" -> departures.onSite(ids).stream()
				.map(d -> item(kind, d.getId(), d.getTitle(), d.getCity()))
				.toList();
			case "TRAVEL_GROUP" -> community.isOff() ? List.of() : ids.stream()
				.map(trips::find)
				.flatMap(Optional::stream)
				.filter(trips::isListed)
				.map(t -> item(kind, t.getId(), t.getTitle(), t.getCity()))
				.toList();
			case "PASSPORT" -> ids.stream()
				.map(number -> passports.findPublic(Integer.parseInt(number)))
				.flatMap(Optional::stream)
				.map(p -> item(kind, String.valueOf(p.getNumber()), p.getName(), null))
				.toList();
			case "PAGE" -> ids.stream()
				.filter(page -> !(community.isOff() && COMMUNITY_PAGES.contains(page)))
				.map(page -> new AssistantDtos.LinkView(kind, page, null, null, null))
				.toList();
			default -> List.of();
		};
	}

	private static AssistantDtos.LinkView item(String kind, String id, String name, String city) {
		return new AssistantDtos.LinkView(kind, id, name, city, null);
	}

	private static String name(String first, String last) {
		return Stream.of(first, last).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(" "));
	}
}
