package ma.marocsphere.modules.trips.services;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.itineraries.models.StopKind;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import ma.marocsphere.modules.trips.dto.TripDtos;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMember;
import ma.marocsphere.modules.trips.models.TripProposal;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * The itinerary of a travel group, made together (D-212): each member proposes stops and guides, all vote, the
 * organiser keeps what the group does. Any member copies it into their own trips.
 */
@Service
public class TripProposalService {

	public static final int MAX_PROPOSALS = 100;

	private final MongoTemplate mongo;
	private final TripService trips;
	private final ItineraryService itineraries;
	private final Clock clock;

	public TripProposalService(MongoTemplate mongo, TripService trips, ItineraryService itineraries, Clock clock) {
		this.mongo = mongo;
		this.trips = trips;
		this.itineraries = itineraries;
		this.clock = clock;
	}

	/** Day by day, those for the whole trip first; the most wanted of a day first. */
	public List<TripProposal> list(String userId, String tripId) {
		trips.requireMember(userId, tripId);
		return of(tripId);
	}

	private List<TripProposal> of(String tripId) {
		List<TripProposal> found = new ArrayList<>(
				mongo.find(Query.query(Criteria.where("tripId").is(tripId)), TripProposal.class));
		found.sort(Comparator.comparingInt((TripProposal p) -> p.getDay() == null ? 0 : p.getDay())
			.thenComparing(p -> -p.getVoterUserIds().size())
			.thenComparing(TripProposal::getCreatedAt)
			.thenComparing(TripProposal::getId));
		return found;
	}

	/** Their own vote is counted at once. */
	public TripProposal propose(String userId, String tripId, TripDtos.ProposalRequest req) {
		trips.requireActive(userId, tripId);
		TripGroup trip = trips.require(tripId);
		if (req.day() != null && req.day() > days(trip)) {
			throw UserService.invalidField("day", "This trip has " + days(trip) + " days");
		}
		Itinerary.Stop stop = itineraries.checkedStop(req.kind(), req.refId(), req.title(), req.note());
		List<TripProposal> known = of(tripId);
		if (known.size() >= MAX_PROPOSALS) {
			throw new AppException(ErrorCode.TRIP_PROPOSAL_LIMIT_REACHED);
		}
		if (stop.kind().linked() && known.stream().anyMatch(p -> p.getKind() == stop.kind()
				&& stop.refId().equals(p.getRefId()) && Objects.equals(p.getDay(), req.day()))) {
			throw new AppException(ErrorCode.TRIP_PROPOSAL_EXISTS);
		}
		return mongo.insert(new TripProposal(tripId, userId, req.day(), stop.kind(), stop.refId(), stop.title(),
				stop.note(), clock.instant()));
	}

	/** Voting twice, or taking back a vote never given, changes nothing. */
	public TripProposal vote(String userId, String tripId, String id, boolean wanted) {
		trips.requireActive(userId, tripId);
		return change(tripId, id,
				wanted ? new Update().addToSet("voterUserIds", userId) : new Update().pull("voterUserIds", userId));
	}

	/** The organiser decides, whatever the votes. */
	public TripProposal keep(String userId, String tripId, String id, boolean kept) {
		if (!trips.requireActive(userId, tripId).isOrganiser()) {
			throw new AppException(ErrorCode.TRIP_ORGANISER_ONLY);
		}
		return change(tripId, id, Update.update("kept", kept));
	}

	/** By whoever proposed it, or the organiser. */
	public void delete(String userId, String tripId, String id) {
		TripMember me = trips.requireActive(userId, tripId);
		TripProposal p = mongo.findOne(byId(tripId, id), TripProposal.class);
		if (p == null) {
			throw notFound();
		}
		if (!me.isOrganiser() && !p.getUserId().equals(userId)) {
			throw new AppException(ErrorCode.TRIP_ORGANISER_ONLY);
		}
		mongo.remove(byId(tripId, id), TripProposal.class);
	}

	/**
	 * What the organiser kept, as a trip of this member's own: theirs to change, share or print. What left the site
	 * meanwhile is left out; what is for the whole trip comes on the first day.
	 */
	public Itinerary copy(String userId, String tripId) {
		trips.requireMember(userId, tripId);
		TripGroup trip = trips.require(tripId);
		List<TripProposal> kept = of(tripId).stream().filter(TripProposal::isKept).toList();
		if (kept.isEmpty()) {
			throw new AppException(ErrorCode.TRIP_NOTHING_KEPT);
		}
		List<ItineraryDtos.StopView> now = views(kept);
		List<List<ItineraryDtos.StopRequest>> days = new ArrayList<>();
		for (int d = 0; d < days(trip); d++) {
			days.add(new ArrayList<>());
		}
		for (int i = 0; i < kept.size(); i++) {
			TripProposal p = kept.get(i);
			// The organiser may have shortened the trip since.
			int day = p.getDay() == null ? 0 : Math.min(p.getDay(), days.size()) - 1;
			if (now.get(i).available() && days.get(day).size() < ItineraryDtos.MAX_STOPS_PER_DAY) {
				days.get(day).add(new ItineraryDtos.StopRequest(p.getKind(), p.getRefId(),
						p.getKind() == StopKind.NOTE ? p.getTitle() : null, null, p.getNote()));
			}
		}
		return itineraries.create(userId, new ItineraryDtos.Request(trip.getTitle(), trip.getStartDate(), null,
				days.stream().map(stops -> new ItineraryDtos.DayRequest(trip.getCity(), null, stops)).toList()));
	}

	/** Each with the name its target has now, in the same order. */
	public List<ItineraryDtos.StopView> views(List<TripProposal> list) {
		return itineraries.stopViews(
				list.stream().map(p -> new Itinerary.Stop(p.getKind(), p.getRefId(), p.getTitle(), null, p.getNote())).toList());
	}

	private static int days(TripGroup t) {
		return (int) ChronoUnit.DAYS.between(t.getStartDate(), t.getEndDate()) + 1;
	}

	private TripProposal change(String tripId, String id, Update update) {
		TripProposal changed = mongo.findAndModify(byId(tripId, id), update, FindAndModifyOptions.options().returnNew(true),
				TripProposal.class);
		if (changed == null) {
			throw notFound();
		}
		return changed;
	}

	private static Query byId(String tripId, String id) {
		if (id == null || !ObjectId.isValid(id)) {
			throw notFound();
		}
		return Query.query(Criteria.where("_id").is(id).and("tripId").is(tripId));
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Proposal not found");
	}
}
