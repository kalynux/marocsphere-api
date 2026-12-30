package ma.marocsphere.modules.itineraries.services;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.itineraries.models.StopKind;
import ma.marocsphere.modules.itineraries.repositories.ItineraryRepository;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.landmarks.services.LandmarkService;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * A client's itineraries (3.8, D-16, D-60): built and edited by the client, the whole itinerary
 * sent on every save. A new linked stop must point at a landmark or at something on the
 * marketplace; a stop already saved stays even once its target is gone, and reads as unavailable.
 */
@Service
public class ItineraryService {

	public static final int MAX_ITINERARIES = 100;

	private static final SecureRandom RANDOM = new SecureRandom();

	private final ItineraryRepository itineraries;
	private final ClientService clients;
	private final LandmarkService landmarks;
	private final ExperienceService experiences;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final UserService users;

	public ItineraryService(ItineraryRepository itineraries, ClientService clients, LandmarkService landmarks,
			ExperienceService experiences, ArtisanService artisans, GuideService guides, UserService users) {
		this.itineraries = itineraries;
		this.clients = clients;
		this.landmarks = landmarks;
		this.experiences = experiences;
		this.artisans = artisans;
		this.guides = guides;
		this.users = users;
	}

	// ── The client ───────────────────────────────────────────────────────────

	public Page<Itinerary> page(String userId, Pageable pageable) {
		return itineraries.findByClientId(clients.requireOwn(userId).getId(), pageable);
	}

	public Itinerary own(String userId, String id) {
		String clientId = clients.requireOwn(userId).getId();
		return (id == null || !ObjectId.isValid(id) ? Optional.<Itinerary>empty()
				: itineraries.findByIdAndClientId(id, clientId))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Itinerary not found"));
	}

	/** Those of these trips that are shared by a link, by id (the posts that point at one, D-103). */
	public Map<String, Itinerary> sharedByIds(Collection<String> ids) {
		return itineraries.findAllById(ids.stream().filter(ObjectId::isValid).distinct().toList())
			.stream()
			.filter(it -> it.getShareToken() != null)
			.collect(Collectors.toMap(Itinerary::getId, it -> it));
	}

	public Itinerary create(String userId, ItineraryDtos.Request req) {
		return create(userId, req, false);
	}

	/** A trip the assistant drafted and the client saved (3.9, D-62): the same rules, marked AI. */
	public Itinerary createGenerated(String userId, ItineraryDtos.Request req) {
		return create(userId, req, true);
	}

	private Itinerary create(String userId, ItineraryDtos.Request req, boolean generatedByAi) {
		String clientId = clients.requireOwn(userId).getId();
		if (itineraries.countByClientId(clientId) >= MAX_ITINERARIES) {
			throw new AppException(ErrorCode.ITINERARY_LIMIT_REACHED,
					"At most " + MAX_ITINERARIES + " itineraries: delete some first");
		}
		Itinerary it = new Itinerary(clientId, generatedByAi);
		apply(it, req);
		return itineraries.save(it);
	}

	/** Replaces everything but {@code generatedByAi}. */
	public Itinerary update(String userId, String id, ItineraryDtos.Request req) {
		Itinerary it = own(userId, id);
		apply(it, req);
		return saveOrConflict(it);
	}

	private Itinerary saveOrConflict(Itinerary it) {
		try {
			return itineraries.save(it);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The itinerary changed meanwhile: reload it and try again");
		}
	}

	public void delete(String userId, String id) {
		itineraries.delete(own(userId, id));
	}

	// ── The public link (D-207) ──────────────────────────────────────────────

	/** The link follows the trip: whoever has it sees the changes made since. */
	public String share(String userId, String id) {
		Itinerary it = own(userId, id);
		if (it.getShareToken() == null) {
			byte[] secret = new byte[16];
			RANDOM.nextBytes(secret);
			it.setShareToken(Base64.getUrlEncoder().withoutPadding().encodeToString(secret));
			saveOrConflict(it);
		}
		return it.getShareToken();
	}

	public void stopSharing(String userId, String id) {
		Itinerary it = own(userId, id);
		if (it.getShareToken() != null) {
			it.setShareToken(null);
			saveOrConflict(it);
		}
	}

	/** Only the places still there: the name of an artisan or a guide who left is not shown to strangers. */
	public ItineraryDtos.SharedTrip shared(String token) {
		Itinerary it = itineraries.findByShareToken(token)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "No trip is shared by this link"));
		Targets targets = targets(stopsOf(List.of(it)));
		List<ItineraryDtos.SharedDay> days = new ArrayList<>();
		for (Itinerary.Day d : it.getDays()) {
			List<ItineraryDtos.SharedStop> stops = new ArrayList<>();
			for (Itinerary.Stop s : d.stops()) {
				if (s.kind().linked()) {
					targets.title(s.kind(), s.refId()).ifPresent(title -> stops.add(sharedStop(s, title, targets)));
				}
			}
			days.add(new ItineraryDtos.SharedDay(days.size() + 1, d.city(), stops));
		}
		return new ItineraryDtos.SharedTrip(it.getTitle(), days);
	}

	private static ItineraryDtos.SharedStop sharedStop(Itinerary.Stop s, String title, Targets targets) {
		if (s.kind() == StopKind.LANDMARK) {
			Landmark l = targets.landmarks().get(s.refId());
			return new ItineraryDtos.SharedStop(s.kind(), s.refId(), title, l.getLatitude(), l.getLongitude());
		}
		VisitPoint.Public point = targets.points().get(key(s.kind(), s.refId()));
		return new ItineraryDtos.SharedStop(s.kind(), s.refId(), title, point == null ? null : point.latitude(),
				point == null ? null : point.longitude());
	}

	/** A closed client's itineraries are deleted (D-38): they say where the person travels. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && event.role() == Role.CLIENT
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			clients.profileId(event.userId()).ifPresent(itineraries::deleteByClientId);
		}
	}

	// ── Views ────────────────────────────────────────────────────────────────

	public ItineraryDtos.ItineraryView view(Itinerary it) {
		Targets targets = targets(stopsOf(List.of(it)));
		List<ItineraryDtos.DayView> days = new ArrayList<>();
		for (int i = 0; i < it.getDays().size(); i++) {
			Itinerary.Day d = it.getDays().get(i);
			List<ItineraryDtos.StopView> stops = d.stops().stream().map(s -> stopView(s, targets)).toList();
			days.add(new ItineraryDtos.DayView(i + 1, it.getStartDate() == null ? null : it.getStartDate().plusDays(i),
					d.city(), d.note(), stops));
		}
		return new ItineraryDtos.ItineraryView(it.getId(), it.getTitle(), it.getStartDate(), endDate(it), it.getNotes(),
				it.isGeneratedByAi(), days, it.getShareToken(), it.getCreatedAt(), it.getUpdatedAt());
	}

	public List<ItineraryDtos.ItinerarySummary> summaries(List<Itinerary> list) {
		return list.stream().map(it -> {
			Set<String> cities = new LinkedHashSet<>();
			it.getDays().stream().map(Itinerary.Day::city).filter(c -> c != null).forEach(cities::add);
			int stops = it.getDays().stream().mapToInt(d -> d.stops().size()).sum();
			return new ItineraryDtos.ItinerarySummary(it.getId(), it.getTitle(), it.getStartDate(), endDate(it),
					it.getDays().size(), stops, List.copyOf(cities), it.isGeneratedByAi(), it.getShareToken(),
					it.getCreatedAt(), it.getUpdatedAt());
		}).toList();
	}

	/** Stops kept elsewhere (the proposals of a travel group, D-212), each as it is now, in the same order. */
	public List<ItineraryDtos.StopView> stopViews(List<Itinerary.Stop> stops) {
		Targets targets = targets(stops);
		return stops.stream().map(s -> stopView(s, targets)).toList();
	}

	/** One stop by the rules of a trip, with its target's name. @throws AppException when nothing on the site has this id */
	public Itinerary.Stop checkedStop(StopKind kind, String refId, String title, String note) {
		Itinerary.Stop s = checked(new ItineraryDtos.StopRequest(kind, refId, title, null, note), "stop");
		if (!kind.linked()) {
			return s;
		}
		String name = targets(List.of(s)).title(kind, s.refId())
			.orElseThrow(() -> UserService.invalidField("stop.refId", "Nothing on the site has this id"));
		return new Itinerary.Stop(kind, s.refId(), name, null, s.note());
	}

	private static ItineraryDtos.StopView stopView(Itinerary.Stop s, Targets targets) {
		if (!s.kind().linked()) {
			return new ItineraryDtos.StopView(s.kind(), null, s.title(), s.time(), s.note(), true, null, null);
		}
		Optional<String> current = targets.title(s.kind(), s.refId());
		Landmark landmark = s.kind() == StopKind.LANDMARK ? targets.landmarks().get(s.refId()) : null;
		return new ItineraryDtos.StopView(s.kind(), s.refId(), current.orElse(s.title()), s.time(), s.note(),
				current.isPresent(), landmark == null ? null : landmark.getLatitude(),
				landmark == null ? null : landmark.getLongitude());
	}

	private static LocalDate endDate(Itinerary it) {
		return it.getStartDate() == null ? null : it.getStartDate().plusDays(Math.max(it.getDays().size(), 1) - 1L);
	}

	// ── Saving ───────────────────────────────────────────────────────────────

	private void apply(Itinerary it, ItineraryDtos.Request req) {
		List<ItineraryDtos.DayRequest> days = req.days() == null ? List.of() : req.days();
		Map<String, String> saved = new HashMap<>();
		for (Itinerary.Stop s : stopsOf(List.of(it))) {
			saved.put(key(s.kind(), s.refId()), s.title());
		}
		// What each linked stop points at, checked first.
		List<Itinerary.Stop> requested = new ArrayList<>();
		for (int i = 0; i < days.size(); i++) {
			List<ItineraryDtos.StopRequest> stops = days.get(i).stops() == null ? List.of() : days.get(i).stops();
			for (int j = 0; j < stops.size(); j++) {
				requested.add(checked(stops.get(j), "days[" + i + "].stops[" + j + "]"));
			}
		}
		Targets targets = targets(requested);
		List<Itinerary.Day> built = new ArrayList<>();
		int n = 0;
		for (int i = 0; i < days.size(); i++) {
			ItineraryDtos.DayRequest d = days.get(i);
			List<Itinerary.Stop> stops = new ArrayList<>();
			int count = d.stops() == null ? 0 : d.stops().size();
			for (int j = 0; j < count; j++) {
				Itinerary.Stop s = requested.get(n++);
				if (s.kind().linked()) {
					String title = targets.title(s.kind(), s.refId()).orElse(saved.get(key(s.kind(), s.refId())));
					if (title == null) {
						throw UserService.invalidField("days[" + i + "].stops[" + j + "].refId",
								s.kind() == StopKind.LANDMARK ? "No landmark has this id"
										: "Nothing on the marketplace has this id");
					}
					s = new Itinerary.Stop(s.kind(), s.refId(), title, s.time(), s.note());
				}
				stops.add(s);
			}
			built.add(new Itinerary.Day(blankToNull(d.city()), blankToNull(d.note()), stops));
		}
		it.setTitle(req.title().strip());
		it.setStartDate(req.startDate());
		it.setNotes(blankToNull(req.notes()));
		it.setDays(built);
	}

	/** The stop's own rules; its target is checked after, all at once. */
	private static Itinerary.Stop checked(ItineraryDtos.StopRequest s, String path) {
		String refId = blankToNull(s.refId());
		if (!s.kind().linked()) {
			if (refId != null) {
				throw UserService.invalidField(path + ".refId", "A NOTE points at nothing: leave refId out");
			}
			String title = blankToNull(s.title());
			if (title == null) {
				throw UserService.invalidField(path + ".title", "A NOTE needs a title");
			}
			return new Itinerary.Stop(StopKind.NOTE, null, title, s.time(), blankToNull(s.note()));
		}
		if (refId == null || !ObjectId.isValid(refId)) {
			throw UserService.invalidField(path + ".refId", "A " + s.kind() + " stop needs the id of its target");
		}
		return new Itinerary.Stop(s.kind(), refId, null, s.time(), blankToNull(s.note()));
	}

	// ── Targets ──────────────────────────────────────────────────────────────

	/**
	 * The current name of each target still there, by kind and id; landmarks whole, for the map; the points artisans and
	 * guides agreed to show, by {@link #key}.
	 */
	private record Targets(Map<StopKind, Map<String, String>> titles, Map<String, Landmark> landmarks,
			Map<String, VisitPoint.Public> points) {

		Optional<String> title(StopKind kind, String id) {
			return Optional.ofNullable(titles.getOrDefault(kind, Map.of()).get(id));
		}
	}

	private Targets targets(Collection<Itinerary.Stop> stops) {
		Map<StopKind, Set<String>> ids = new EnumMap<>(StopKind.class);
		for (Itinerary.Stop s : stops) {
			if (s.kind().linked()) {
				ids.computeIfAbsent(s.kind(), k -> new HashSet<>()).add(s.refId());
			}
		}
		Map<StopKind, Map<String, String>> titles = new EnumMap<>(StopKind.class);
		Map<String, Landmark> found = Map.of();
		Map<String, VisitPoint.Public> points = new HashMap<>();
		for (Map.Entry<StopKind, Set<String>> e : ids.entrySet()) {
			Set<String> list = e.getValue();
			switch (e.getKey()) {
				case LANDMARK -> {
					found = landmarks.findByIds(list);
					titles.put(StopKind.LANDMARK,
							found.values().stream().collect(Collectors.toMap(Landmark::getId, Landmark::getName)));
				}
				case EXPERIENCE -> titles.put(StopKind.EXPERIENCE, experiences.publicByIds(list).stream()
					.collect(Collectors.toMap(Experience::getId, Experience::getTitle)));
				case ARTISAN -> {
					Map<String, String> names = new HashMap<>();
					artisans.publicProfiles(list).values().forEach(a -> {
						names.put(a.id(), fullName(a.firstName(), a.lastName()));
						points.put(key(StopKind.ARTISAN, a.id()), a.visitPoint());
					});
					titles.put(StopKind.ARTISAN, names);
				}
				case GUIDE -> {
					Map<String, String> names = new HashMap<>();
					guides.publicProfiles(list).values().forEach(g -> {
						names.put(g.id(), fullName(g.firstName(), g.lastName()));
						points.put(key(StopKind.GUIDE, g.id()), g.visitPoint());
					});
					titles.put(StopKind.GUIDE, names);
				}
				case NOTE -> {
				}
			}
		}
		return new Targets(titles, found, points);
	}

	private static List<Itinerary.Stop> stopsOf(List<Itinerary> list) {
		return list.stream().flatMap(it -> it.getDays().stream()).flatMap(d -> d.stops().stream()).toList();
	}

	private static String key(StopKind kind, String refId) {
		return kind + "|" + refId;
	}

	private static String fullName(String first, String last) {
		return ((first == null ? "" : first) + " " + (last == null ? "" : last)).strip();
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}
}
