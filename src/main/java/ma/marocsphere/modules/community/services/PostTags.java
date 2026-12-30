package ma.marocsphere.modules.community.services;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.models.PostTagType;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import ma.marocsphere.modules.landmarks.services.LandmarkService;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** What posts point at, read through the modules that own it: only what a visitor can open. */
@Component
public class PostTags {

	private record Target(String title, String shareToken) {
	}

	private final LandmarkService landmarks;
	private final GuideService guides;
	private final ArtisanService artisans;
	private final ExperienceService experiences;
	private final ItineraryService itineraries;
	private final ClientService clients;

	public PostTags(LandmarkService landmarks, GuideService guides, ArtisanService artisans,
			ExperienceService experiences, ItineraryService itineraries, ClientService clients) {
		this.landmarks = landmarks;
		this.guides = guides;
		this.artisans = artisans;
		this.experiences = experiences;
		this.itineraries = itineraries;
		this.clients = clients;
	}

	/** The tags to keep, each once. A trip must be the author's own, and shared already: a tag never shares one. */
	List<Post.Tag> of(String userId, List<CommunityDtos.TagRequest> asked) {
		if (asked == null) {
			return new ArrayList<>();
		}
		List<Post.Tag> list = asked.stream()
			.map(t -> new Post.Tag(t.type(), UserService.validId(t.id().trim(), "tags")))
			.distinct()
			.collect(Collectors.toCollection(ArrayList::new));
		List<String> trips = list.stream().filter(t -> t.type() == PostTagType.ITINERARY).map(Post.Tag::itemId).toList();
		if (!trips.isEmpty()) {
			String clientId = clients.requireOwn(userId).getId();
			Map<String, Itinerary> shared = itineraries.sharedByIds(trips);
			if (!trips.stream().allMatch(id -> shared.containsKey(id) && clientId.equals(shared.get(id).getClientId()))) {
				throw UserService.invalidField("tags", "A trip must be your own, and shared by a link first");
			}
		}
		if (views(list).size() != list.size()) {
			throw UserService.invalidField("tags", "One of these is not on the site");
		}
		return list;
	}

	/** Without those that left the site. */
	List<CommunityDtos.TagView> views(List<Post.Tag> tags) {
		return views(tags, targets(tags));
	}

	/** Several posts in one lookup per kind, by post id. */
	Map<String, List<CommunityDtos.TagView>> viewsOf(Collection<Post> posts) {
		Map<PostTagType, Map<String, Target>> targets = targets(
				posts.stream().flatMap(p -> p.getTags().stream()).toList());
		return posts.stream().collect(Collectors.toMap(Post::getId, p -> views(p.getTags(), targets)));
	}

	private static List<CommunityDtos.TagView> views(List<Post.Tag> tags, Map<PostTagType, Map<String, Target>> targets) {
		return tags.stream().flatMap(t -> {
			Target target = targets.getOrDefault(t.type(), Map.of()).get(t.itemId());
			return target == null ? Stream.<CommunityDtos.TagView>empty()
					: Stream.of(new CommunityDtos.TagView(t.type(), t.itemId(), target.title(), target.shareToken()));
		}).toList();
	}

	private Map<PostTagType, Map<String, Target>> targets(List<Post.Tag> tags) {
		Map<PostTagType, Map<String, Target>> found = new EnumMap<>(PostTagType.class);
		tags.stream()
			.collect(Collectors.groupingBy(Post.Tag::type, Collectors.mapping(Post.Tag::itemId, Collectors.toSet())))
			.forEach((type, ids) -> found.put(type, targets(type, ids)));
		return found;
	}

	private Map<String, Target> targets(PostTagType type, Collection<String> ids) {
		Map<String, Target> found = new HashMap<>();
		switch (type) {
			case LANDMARK -> landmarks.findByIds(ids).values()
				.forEach(l -> found.put(l.getId(), new Target(l.getName(), null)));
			case GUIDE -> guides.publicProfiles(ids).values()
				.forEach(g -> found.put(g.id(), new Target(name(g.firstName(), g.lastName()), null)));
			case ARTISAN -> artisans.publicProfiles(ids).values()
				.forEach(a -> found.put(a.id(), new Target(name(a.firstName(), a.lastName()), null)));
			case EXPERIENCE -> experiences.publicByIds(ids)
				.forEach(e -> found.put(e.getId(), new Target(e.getTitle(), null)));
			case ITINERARY -> itineraries.sharedByIds(ids).values()
				.forEach(i -> found.put(i.getId(), new Target(i.getTitle(), i.getShareToken())));
		}
		return found;
	}

	private static String name(String first, String last) {
		return Stream.of(first, last).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(" "));
	}
}
