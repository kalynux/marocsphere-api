package ma.marocsphere.modules.departures.services;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.reminders.Reminders;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.services.BookingService;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.cooperatives.models.Cooperative;
import ma.marocsphere.modules.cooperatives.services.CooperativePageService;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.events.DepartureEvents;
import ma.marocsphere.modules.departures.models.CancelCause;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureSeat;
import ma.marocsphere.modules.departures.models.DepartureStatus;
import ma.marocsphere.modules.departures.models.HostType;
import ma.marocsphere.modules.departures.models.ProgrammeStep;
import ma.marocsphere.modules.departures.models.SeatReview;
import ma.marocsphere.modules.departures.models.SeatStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.network.services.PartnerService;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * The departures and who joins them (D-213). A guide on the marketplace opens their own; staff open those of a
 * cooperative, which has no account. Places are taken in the same transaction as the traveller's seat, so that a
 * departure never holds more people than it can. No money moves here.
 */
@Service
public class DepartureService {

	/** Departures to come that one host may have at once. */
	public static final int MAX_UPCOMING = 10;

	/** Departures to come that one traveller may be in at once. */
	public static final int MAX_JOINED = 10;

	/**
	 * Between the last day to join and the first one, at least: it is cancelled the day after, so 48 hours before an
	 * outing of one day, and a week before a longer one (D-214).
	 */
	public static final int DAYS_TO_TELL = 3;

	public static final int DAYS_TO_TELL_LONGER = 8;

	/** "Do you still come?", that many days before it leaves (D-214). */
	public static final int DAYS_TO_ASK = 3;

	/** What travellers wrote to the host is erased that many days after the end (D-214). */
	public static final int DAYS_TO_KEEP_NOTES = 90;

	private static final List<SeatStatus> IN_IT = List.of(SeatStatus.JOINED, SeatStatus.WAITING);

	public static final Sort SOONEST = Sort.by("startDate", "_id");

	private static final FindAndModifyOptions RETURN_NEW = FindAndModifyOptions.options().returnNew(true);

	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final GuideService guides;
	private final CooperativePageService cooperatives;
	private final ArtisanService artisans;
	private final BookingService bookings;
	private final PartnerService partners;
	private final Reminders reminders;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public DepartureService(MongoTemplate mongo, Transactions transactions, GuideService guides,
			CooperativePageService cooperatives, ArtisanService artisans, BookingService bookings,
			PartnerService partners, Reminders reminders, ApplicationEventPublisher events, Clock clock) {
		this.mongo = mongo;
		this.transactions = transactions;
		this.guides = guides;
		this.cooperatives = cooperatives;
		this.artisans = artisans;
		this.bookings = bookings;
		this.partners = partners;
		this.reminders = reminders;
		this.events = events;
		this.clock = clock;
	}

	// ── The site ─────────────────────────────────────────────────────────────

	/** Every field may be null. {@code from} and {@code to}: the departures of which one day at least is in between. */
	public record Filter(String city, LocalDate from, LocalDate to, String language, String guideId,
			String cooperativeId) {
	}

	/** To come, neither cancelled nor about to be. */
	private Criteria goingOn() {
		return new Criteria().andOperator(Criteria.where("startDate").gt(today()), Criteria.where("pausedAt").is(null),
				new Criteria().orOperator(Criteria.where("status").is(DepartureStatus.CONFIRMED),
						Criteria.where("status").is(DepartureStatus.OPEN).and("decideBy").gte(today())));
	}

	/** Those whose guide or cooperative is on the site: a guide who leaves it takes theirs with them. */
	public Page<Departure> page(Filter f, Pageable pageable) {
		if (f.from() != null && f.to() != null && f.to().isBefore(f.from())) {
			throw UserService.invalidField("to", "to is not before from");
		}
		List<Criteria> all = new ArrayList<>(List.of(goingOn()));
		if (f.from() != null) {
			all.add(Criteria.where("endDate").gte(f.from()));
		}
		if (f.to() != null) {
			all.add(Criteria.where("startDate").lte(f.to()));
		}
		if (f.city() != null && !f.city().isBlank()) {
			all.add(Criteria.where("cityKey").is(NameKey.of(f.city())));
		}
		if (f.language() != null && !f.language().isBlank()) {
			all.add(Criteria.where("languages").is(f.language().trim()));
		}
		if (f.guideId() != null) {
			all.add(Criteria.where("guideId").is(validId(f.guideId())));
		}
		if (f.cooperativeId() != null) {
			all.add(Criteria.where("cooperativeId").is(validId(f.cooperativeId())));
		}
		Criteria found = new Criteria().andOperator(all);
		Set<String> onSite = hostsOnSite(hostIds(found, "guideId"), hostIds(found, "cooperativeId"));
		return page(new Criteria().andOperator(found, new Criteria().orOperator(Criteria.where("guideId").in(onSite),
				Criteria.where("cooperativeId").in(onSite))), pageable);
	}

	private List<String> hostIds(Criteria criteria, String field) {
		return mongo.findDistinct(Query.query(criteria), field, Departure.class, ObjectId.class)
			.stream()
			.filter(Objects::nonNull)
			.map(ObjectId::toHexString)
			.toList();
	}

	/** Of these guides and cooperatives, those with a page on the site. */
	public Set<String> hostsOnSite(Collection<String> guideIds, Collection<String> cooperativeIds) {
		Set<String> onSite = new HashSet<>();
		if (!guideIds.isEmpty()) {
			mongo.find(Query.query(GuideService.listedCriteria().and("_id").in(guideIds)), Guide.class)
				.forEach(g -> onSite.add(g.getId()));
		}
		if (!cooperativeIds.isEmpty()) {
			mongo.find(Query.query(CooperativePageService.publicCriteria().and("_id").in(cooperativeIds)), Cooperative.class)
				.forEach(c -> onSite.add(c.getId()));
		}
		return onSite;
	}

	/** Of these ids, the departures visitors find. */
	public List<Departure> onSite(Collection<String> ids) {
		return mongo.find(Query.query(Criteria.where("_id").in(ids.stream().filter(ObjectId::isValid).toList())), Departure.class)
			.stream()
			.filter(this::isOnSite)
			.toList();
	}

	/** Those that visitors may join or that leave today, whoever the host is; the first to leave first. */
	public List<Departure> current() {
		return mongo.find(Query.query(Criteria.where("status")
			.in(DepartureStatus.OPEN, DepartureStatus.CONFIRMED)
			.and("endDate")
			.gte(today())).with(SOONEST), Departure.class);
	}

	/** The departures of their cooperative that this artisan receives, until 30 days after; the first to leave first. */
	public List<Departure> receivedBy(String userId) {
		return mongo.find(Query.query(Criteria.where("artisanId")
			.is(artisans.requireOwn(userId).getId())
			.and("endDate")
			.gte(today().minusDays(30))).with(SOONEST), Departure.class);
	}

	public boolean isOnSite(Departure d) {
		return isGoingOn(d) && !hostsOnSite(d.getGuideId() == null ? List.of() : List.of(d.getGuideId()),
				d.getCooperativeId() == null ? List.of() : List.of(d.getCooperativeId()))
			.isEmpty();
	}

	/** Who joined it reads it whatever happened to it; the others only while it is on the site. */
	public Departure requireVisible(String viewerId, String id) {
		Departure d = require(id);
		boolean inIt = viewerId != null
				&& seat(id, viewerId).filter(s -> IN_IT.contains(s.getStatus())).isPresent();
		if (!inIt && !isOnSite(d)) {
			throw notFound();
		}
		return d;
	}

	public boolean isGoingOn(Departure d) {
		return d.getPausedAt() == null && d.getStartDate().isAfter(today()) && (d.getStatus() == DepartureStatus.CONFIRMED
				|| d.getStatus() == DepartureStatus.OPEN && !d.getDecideBy().isBefore(today()));
	}

	public boolean isPast(Departure d) {
		return d.getEndDate().isBefore(today());
	}

	public Departure require(String id) {
		return Optional.ofNullable(mongo.findById(validId(id), Departure.class)).orElseThrow(DepartureService::notFound);
	}

	// ── The travellers ───────────────────────────────────────────────────────

	/** Those they are in or wait for, the ended and cancelled ones too. */
	public List<Departure> joinedBy(String userId) {
		List<String> ids = mongo
			.find(Query.query(Criteria.where("userId").is(userId).and("status").in(IN_IT)), DepartureSeat.class)
			.stream()
			.map(DepartureSeat::getDepartureId)
			.toList();
		return mongo.find(Query.query(Criteria.where("_id").in(ids)).with(SOONEST.descending()), Departure.class);
	}

	/** Where this person stands in each of these departures, by departure id. */
	public Map<String, DepartureSeat> seatsOf(String userId, Collection<String> departureIds) {
		return userId == null || departureIds.isEmpty() ? Map.of()
				: mongo
					.find(Query.query(Criteria.where("userId").is(userId).and("departureId").in(departureIds)),
							DepartureSeat.class)
					.stream()
					.collect(Collectors.toMap(DepartureSeat::getDepartureId, s -> s));
	}

	/**
	 * Takes the places at once: the host has nothing to accept. The one who completes the minimum confirms the departure.
	 * Joining again changes nothing. With {@code waitlist}, who does not fit waits for places to be given back.
	 */
	public void join(String userId, String id, DepartureDtos.JoinRequest req) {
		Departure d = requireVisible(userId, id);
		DepartureSeat known = seat(id, userId).orElse(null);
		if (known != null && known.getStatus() == SeatStatus.JOINED) {
			return;
		}
		boolean wait = Boolean.TRUE.equals(req.waitlist());
		if (known != null && known.getStatus() == SeatStatus.WAITING && wait && known.getPeople() == req.people()) {
			return;
		}
		if (known != null && known.getStatus() == SeatStatus.REMOVED) {
			throw new AppException(ErrorCode.DEPARTURE_JOIN_REFUSED);
		}
		requireGoingOn(d);
		if (req.people() > d.getMaxPeople()) {
			throw UserService.invalidField("people", "This departure takes " + d.getMaxPeople() + " people at most");
		}
		if (joinedBy(userId).stream().filter(o -> isGoingOn(o) && !o.getId().equals(id)).count() >= MAX_JOINED) {
			throw new AppException(ErrorCode.DEPARTURE_JOIN_LIMIT_REACHED);
		}
		DepartureSeat seat = new DepartureSeat(id, userId, req.people(), blankToNull(req.note()), clock.instant());
		if (known != null) {
			seat.setProposer(known.getProposerId(), known.isNameShared());
		}
		partners.proposer(req.via())
			.ifPresent(p -> seat.setProposer(p.getId(), Boolean.TRUE.equals(req.shareName())));
		if (leavesSoon(d)) {
			// They have just said that they come.
			seat.setComingAt(clock.instant());
		}
		try {
			transactions.writeAgainOnConflict(() -> {
				Departure joined = mongo.findAndModify(Query.query(new Criteria().andOperator(goingOn(),
						Criteria.where("_id").is(id).and("maxPeople").is(d.getMaxPeople()).and("peopleCount")
							.lte(d.getMaxPeople() - req.people()))),
						change().inc("peopleCount", req.people()), RETURN_NEW, Departure.class);
				seat.setStatus(joined == null ? SeatStatus.WAITING : SeatStatus.JOINED);
				if (joined == null) {
					// Written too, so that places given back at the same moment are not missed.
					if (!wait || mongo.findAndModify(Query.query(new Criteria().andOperator(goingOn(),
							Criteria.where("_id").is(id).and("maxPeople").is(d.getMaxPeople()))), change(), RETURN_NEW,
							Departure.class) == null) {
						throw new AppException(ErrorCode.DEPARTURE_FULL);
					}
				}
				if (known == null) {
					mongo.insert(seat);
				}
				else if (mongo.updateFirst(seatIn(known), new Update().set("status", seat.getStatus())
					.set("comingAt", seat.getComingAt())
					.set("people", seat.getPeople())
					.set("note", seat.getNote())
					.set("adultConfirmedAt", seat.getAdultConfirmedAt())
					.set("proposerId", seat.getProposerId() == null ? null : new ObjectId(seat.getProposerId()))
					.set("nameShared", seat.isNameShared())
					.set("statusAt", seat.getStatusAt()), DepartureSeat.class).getModifiedCount() == 0) {
					throw changedMeanwhile();
				}
				if (joined != null) {
					events.publishEvent(new DepartureEvents.Joined(joined, req.people()));
					confirmIfEnough(joined);
				}
				return null;
			});
		}
		catch (DuplicateKeyException ex) {
			// Joined twice at once: the other one counts.
		}
	}

	private void confirmIfEnough(Departure d) {
		if (d.getStatus() == DepartureStatus.OPEN && d.getPeopleCount() >= d.getMinPeople()) {
			confirm(d, false);
		}
	}

	/**
	 * Gives the free places to those who wait, the first to come first; who is too many for them keeps waiting. In the
	 * transaction that freed the places.
	 */
	private Departure letIn(Departure freed) {
		Departure d = freed;
		if (!isGoingOn(d)) {
			return d;
		}
		for (DepartureSeat next : mongo.find(Query
			.query(Criteria.where("departureId").is(d.getId()).and("status").is(SeatStatus.WAITING))
			.with(Sort.by("statusAt", "_id")), DepartureSeat.class)) {
			if (next.getPeople() > d.getMaxPeople() - d.getPeopleCount()) {
				continue;
			}
			Instant now = clock.instant();
			if (mongo.updateFirst(seatIn(next), new Update().set("status", SeatStatus.JOINED).set("statusAt", now),
					DepartureSeat.class).getModifiedCount() == 0) {
				throw changedMeanwhile();
			}
			d = mongo.findAndModify(byId(d.getId()), change().inc("peopleCount", next.getPeople()), RETURN_NEW,
					Departure.class);
			events.publishEvent(new DepartureEvents.Joined(d, next.getPeople()));
			events.publishEvent(new DepartureEvents.PlaceFound(d, next.getUserId(), now));
			confirmIfEnough(d);
		}
		return d;
	}

	private boolean leavesSoon(Departure d) {
		return !d.getStartDate().isAfter(today().plusDays(DAYS_TO_ASK));
	}

	/** It leaves in three days or less, and they have not said yet that they still come. */
	public boolean isAsked(Departure d, DepartureSeat seat) {
		return seat.getStatus() == SeatStatus.JOINED && seat.getComingAt() == null
				&& d.getStatus() == DepartureStatus.CONFIRMED && isGoingOn(d) && leavesSoon(d);
	}

	/** The answer yes; to say no, they give their places back. Answering again changes nothing. */
	public void stillComes(String userId, String id) {
		DepartureSeat seat = seat(id, userId).filter(s -> s.getStatus() == SeatStatus.JOINED)
			.orElseThrow(DepartureService::notFound);
		if (seat.getComingAt() != null) {
			return;
		}
		if (!isAsked(require(id), seat)) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		mongo.updateFirst(seatIn(seat), Update.update("comingAt", clock.instant()), DepartureSeat.class);
	}

	/** Once each. Nobody loses their places by not answering: the host reads who did, and may ask them. */
	public int askWhoStillComes() {
		Map<String, Departure> soon = mongo
			.find(Query.query(Criteria.where("status").is(DepartureStatus.CONFIRMED).and("startDate").gt(today())
				.lte(today().plusDays(DAYS_TO_ASK))), Departure.class)
			.stream()
			.collect(Collectors.toMap(Departure::getId, d -> d));
		List<DepartureSeat> silent = mongo.find(Query.query(Criteria.where("departureId").in(soon.keySet())
			.and("status").is(SeatStatus.JOINED).and("comingAt").is(null)), DepartureSeat.class);
		return reminders.send(silent, clock.instant(),
				s -> "departure-coming:" + s.getId() + ":" + s.getStatusAt().toEpochMilli(),
				s -> seat(s.getDepartureId(), s.getUserId()).filter(now -> isAsked(require(now.getDepartureId()), now))
					.map(now -> new DepartureEvents.StillComing(require(now.getDepartureId()), now.getUserId(),
							now.getStatusAt())));
	}

	/** What they wrote may be about their health or their family: it has no use once the outing is long over. */
	public void eraseNotes() {
		List<String> old = mongo.find(Query.query(Criteria.where("endDate").lt(today().minusDays(DAYS_TO_KEEP_NOTES))),
				Departure.class).stream().map(Departure::getId).toList();
		mongo.updateMulti(Query.query(Criteria.where("departureId").in(old).and("note").ne(null)),
				new Update().unset("note"), DepartureSeat.class);
	}

	/** From the day it starts, once: who joined and was not said to be absent. */
	public boolean isReviewable(Departure d, DepartureSeat seat) {
		return seat.getStatus() == SeatStatus.JOINED && seat.getReview() == null
				&& !Integer.valueOf(0).equals(seat.getPresentPeople()) && d.getStatus() == DepartureStatus.CONFIRMED
				&& !clock.instant().isBefore(d.startAt());
	}

	public void review(String userId, String id, DepartureDtos.ReviewRequest req) {
		Departure d = require(id);
		DepartureSeat seat = seat(id, userId).orElseThrow(DepartureService::notFound);
		if (!isReviewable(d, seat)) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		mongo.updateFirst(seatIn(seat).addCriteria(Criteria.where("review").is(null)),
				Update.update("review", new SeatReview(req.rating(), blankToNull(req.text()), req.priceAsShown(),
						seat.getProposerId() != null && Boolean.TRUE.equals(req.forProposer()), clock.instant())),
				DepartureSeat.class);
	}

	/** On the day or in the week after. {@code people}: how many of them came. */
	public void markPresent(Departure d, String seatId, int people) {
		requireDay(d);
		if (today().isAfter(d.getEndDate().plusDays(7))) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		DepartureSeat seat = requireSeat(d.getId(), seatId);
		if (people > seat.getPeople()) {
			throw UserService.invalidField("people", "They are " + seat.getPeople() + " at most");
		}
		mongo.updateFirst(seatIn(seat), Update.update("presentPeople", people), DepartureSeat.class);
	}

	/** It left, today or before. */
	public void requireDay(Departure d) {
		if (d.getStatus() != DepartureStatus.CONFIRMED) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		if (d.getStartDate().isAfter(today())) {
			throw new AppException(ErrorCode.DEPARTURE_NOT_YET);
		}
	}

	/** Someone who is in it. */
	public DepartureSeat requireSeat(String departureId, String seatId) {
		return seats(departureId, false).stream()
			.filter(s -> s.getId().equals(seatId) && s.getStatus() == SeatStatus.JOINED)
			.findFirst()
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Traveller not found"));
	}

	/** Free until it starts. It stays confirmed: the host decides what to do with the people who are left. */
	public void leave(String userId, String id) {
		DepartureSeat seat = seat(id, userId).orElseThrow(DepartureService::notFound);
		if (!IN_IT.contains(seat.getStatus())) {
			return;
		}
		Departure d = require(id);
		if (d.getStatus() == DepartureStatus.CANCELLED || !clock.instant().isBefore(d.startAt())) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		transactions.writeAgainOnConflict(() -> {
			Departure left = giveBack(seat, SeatStatus.LEFT);
			if (seat.getStatus() == SeatStatus.JOINED) {
				events.publishEvent(new DepartureEvents.Left(left, seat.getPeople()));
				letIn(left);
			}
			return null;
		});
	}

	/** Who only waited had no place to give back. */
	private Departure giveBack(DepartureSeat seat, SeatStatus status) {
		if (mongo.updateFirst(seatIn(seat), new Update().set("status", status).set("statusAt", clock.instant()),
				DepartureSeat.class)
			.getModifiedCount() == 0) {
			throw changedMeanwhile();
		}
		return mongo.findAndModify(byId(seat.getDepartureId()), change().inc("peopleCount", seat.getStatus() == SeatStatus.JOINED ? -seat.getPeople() : 0), RETURN_NEW,
				Departure.class);
	}

	// ── The host ─────────────────────────────────────────────────────────────

	public Page<Departure> ofGuide(String userId, Pageable pageable) {
		return page(Criteria.where("hostUserId").is(userId), pageable);
	}

	public Departure requireOwn(String userId, String id) {
		Departure d = require(id);
		if (!userId.equals(d.getHostUserId())) {
			throw notFound();
		}
		return d;
	}

	/**
	 * A guide's first one waits until staff read it; once one was approved, the next are on the site at once.
	 *
	 * @throws AppException DEPARTURE_HOST_NOT_LISTED unless the guide is certified and on the marketplace
	 */
	public Departure createAsGuide(String userId, DepartureDtos.DepartureRequest req) {
		Guide guide = guides.requireOwn(userId);
		if (!guide.isListed()) {
			throw new AppException(ErrorCode.DEPARTURE_HOST_NOT_LISTED);
		}
		boolean known = mongo.exists(Query.query(Criteria.where("guideId").is(guide.getId()).and("approvedAt").ne(null)),
				Departure.class);
		return create(Departure.ofGuide(guide.getId(), userId, known ? clock.instant() : null),
				Criteria.where("guideId").is(guide.getId()), req);
	}

	/** {@code artisanId}: one of its members, who receives the travellers. */
	public Departure createForCooperative(DepartureDtos.StaffRequest req) {
		String id = cooperatives.requirePublished(req.cooperativeId()).getId();
		if (!ObjectId.isValid(req.artisanId()) || !id.equals(artisans.require(req.artisanId()).getCooperativeId())) {
			throw UserService.invalidField("artisanId", "This artisan is not in this cooperative");
		}
		Departure d = Departure.ofCooperative(id, clock.instant());
		d.setArtisanId(req.artisanId());
		return create(d, Criteria.where("cooperativeId").is(id), req.departure());
	}

	private Departure create(Departure d, Criteria ofHost, DepartureDtos.DepartureRequest req) {
		if (mongo.count(Query.query(ofHost.and("status").ne(DepartureStatus.CANCELLED).and("startDate").gt(today())),
				Departure.class) >= MAX_UPCOMING) {
			throw new AppException(ErrorCode.DEPARTURE_LIMIT_REACHED);
		}
		apply(d, req);
		return writeWithItsTime(() -> mongo.insert(d));
	}

	/** What people joined for does not change under them: {@code DEPARTURE_LOCKED} once someone is in. */
	public Departure update(Departure d, DepartureDtos.DepartureRequest req) {
		if (d.getStatus() != DepartureStatus.PROPOSED || !d.getStartDate().isAfter(today())) {
			requireGoingOn(d);
		}
		if (d.getPeopleCount() > 0) {
			boolean same = d.getStartDate().equals(req.startDate()) && d.getStartTime().equals(req.startTime())
					&& d.getEndDate().equals(req.endDate()) && d.getDecideBy().equals(req.decideBy())
					&& d.getPricePerPerson() == req.pricePerPerson() && d.getMinPeople() == req.minPeople()
					&& d.getCityKey().equals(NameKey.of(req.city()));
			if (!same) {
				throw new AppException(ErrorCode.DEPARTURE_LOCKED);
			}
			if (req.maxPeople() < d.getPeopleCount()) {
				throw UserService.invalidField("maxPeople", "There are already " + d.getPeopleCount() + " people in it");
			}
		}
		apply(d, req);
		// With more room, those who wait may come in.
		return writeWithItsTime(() -> letIn(mongo.save(d)));
	}

	/** The departure and the days its guide or artisan keeps for it, both or neither. */
	private Departure writeWithItsTime(Supplier<Departure> write) {
		try {
			return transactions.write(() -> {
				Departure saved = write.get();
				bookings.hold(saved.hold());
				return saved;
			});
		}
		catch (OptimisticLockingFailureException | DuplicateKeyException ex) {
			throw changedMeanwhile();
		}
	}

	private void apply(Departure d, DepartureDtos.DepartureRequest req) {
		if (req.endDate().isBefore(req.startDate())) {
			throw UserService.invalidField("endDate", "It ends on its first day or later");
		}
		long days = ChronoUnit.DAYS.between(req.startDate(), req.endDate()) + 1;
		if (days > DepartureDtos.MAX_DAYS) {
			throw UserService.invalidField("endDate", "A departure has at most " + DepartureDtos.MAX_DAYS + " days");
		}
		if (req.startDate().isAfter(today().plusYears(2))) {
			throw UserService.invalidField("startDate", "It starts in the two years to come");
		}
		boolean sameDays = req.startDate().equals(d.getStartDate()) && req.endDate().equals(d.getEndDate())
				&& req.decideBy().equals(d.getDecideBy());
		int toTell = days == 1 ? DAYS_TO_TELL : DAYS_TO_TELL_LONGER;
		if (!req.decideBy().equals(d.getDecideBy()) && req.decideBy().isBefore(today())) {
			throw UserService.invalidField("decideBy", "The day to decide is today or later");
		}
		if (!sameDays && req.decideBy().isAfter(req.startDate().minusDays(toTell))) {
			throw UserService.invalidField("decideBy",
					"The day to decide is at least " + toTell + " days before the first one");
		}
		if (req.maxPeople() < req.minPeople()) {
			throw UserService.invalidField("maxPeople", "maxPeople is not below minPeople");
		}
		if (req.programme().stream().anyMatch(s -> s.day() > days)) {
			throw UserService.invalidField("programme", "A step is after the last day");
		}
		d.setTitle(req.title().strip());
		d.setDescription(req.description().strip());
		d.setCity(req.city().strip());
		d.setMeetingPoint(req.meetingPoint().strip());
		d.setStartDate(req.startDate());
		d.setStartTime(req.startTime());
		d.setEndDate(req.endDate());
		d.setDecideBy(req.decideBy());
		d.setMinPeople(req.minPeople());
		d.setMaxPeople(req.maxPeople());
		d.setPricePerPerson(req.pricePerPerson());
		d.setIncluded(req.included().stream().map(String::strip).toList());
		d.setProgramme(req.programme()
			.stream()
			.map(s -> new ProgrammeStep(s.day(), s.title().strip(), blankToNull(s.details())))
			.sorted(Comparator.comparingInt(ProgrammeStep::day))
			.toList());
		d.setLanguages(req.languages().stream().distinct().toList());
	}

	/** The host leaves with fewer people than they asked for. Confirming again changes nothing. */
	public Departure confirmAsHost(Departure d) {
		if (d.getStatus() == DepartureStatus.CONFIRMED) {
			return d;
		}
		requireGoingOn(d);
		if (d.getPeopleCount() == 0) {
			throw new AppException(ErrorCode.DEPARTURE_EMPTY);
		}
		return transactions.writeAgainOnConflict(() -> confirm(d, true));
	}

	private Departure confirm(Departure d, boolean byHost) {
		Departure confirmed = mongo.findAndModify(
				Query.query(Criteria.where("_id").is(d.getId()).and("status").is(DepartureStatus.OPEN).and("peopleCount").gt(0)),
				change().set("status", DepartureStatus.CONFIRMED).set("confirmedAt", clock.instant()), RETURN_NEW,
				Departure.class);
		if (confirmed == null) {
			throw changedMeanwhile();
		}
		events.publishEvent(new DepartureEvents.Confirmed(confirmed, travellers(d.getId()), byHost));
		return confirmed;
	}

	/** Before it starts, for good; the travellers are told why. Cancelling again changes nothing. */
	public Departure cancel(Departure d, CancelCause cause, String reason) {
		if (d.getStatus() == DepartureStatus.CANCELLED) {
			return d;
		}
		if (!clock.instant().isBefore(d.startAt())) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		return cancel(Criteria.where("_id").is(d.getId()).and("status").ne(DepartureStatus.CANCELLED), cause, reason)
			.orElseGet(() -> require(d.getId()));
	}

	/** Empty when no departure is as {@code which} says. */
	private Optional<Departure> cancel(Criteria which, CancelCause cause, String reason) {
		return Optional.ofNullable(transactions.writeAgainOnConflict(() -> {
			Update update = change().set("status", DepartureStatus.CANCELLED)
				.set("cancelledAt", clock.instant())
				.set("cancelCause", cause);
			if (reason != null) {
				update.set("cancelReason", reason.strip());
			}
			Departure cancelled = mongo.findAndModify(Query.query(which), update, RETURN_NEW, Departure.class);
			if (cancelled != null) {
				bookings.release(cancelled.getId());
				events.publishEvent(new DepartureEvents.Cancelled(cancelled,
						seats(cancelled.getId(), false).stream().map(DepartureSeat::getUserId).toList()));
			}
			return cancelled;
		}));
	}

	/** The day to decide is over, and too few people are in, or staff never answered. */
	public List<Departure> undecided() {
		return mongo.find(Query.query(late()), Departure.class);
	}

	public void cancelUndecided(String id) {
		cancel(late().and("_id").is(id), require(id).getStatus() == DepartureStatus.PROPOSED ? CancelCause.NOT_APPROVED
				: CancelCause.MINIMUM_NOT_REACHED, null);
	}

	private Criteria late() {
		return Criteria.where("status").in(DepartureStatus.OPEN, DepartureStatus.PROPOSED).and("decideBy").lt(today());
	}

	/** In the transaction that closes the guide's account. */
	void cancelAllOf(String hostUserId) {
		mongo
			.find(Query.query(Criteria.where("hostUserId").is(hostUserId).and("status").ne(DepartureStatus.CANCELLED)
				.and("startDate").gte(today())), Departure.class)
			.forEach(d -> cancel(Criteria.where("_id").is(d.getId()), CancelCause.HOST_LEFT, null));
	}

	/** In the transaction that closes the traveller's account: their places are free, and nothing about them stays. */
	void forget(String userId) {
		for (DepartureSeat seat : mongo.findAllAndRemove(Query.query(Criteria.where("userId").is(userId)),
				DepartureSeat.class)) {
			if (seat.getStatus() == SeatStatus.JOINED) {
				letIn(mongo.findAndModify(byId(seat.getDepartureId()), change().inc("peopleCount", -seat.getPeople()), RETURN_NEW,
						Departure.class));
			}
		}
	}

	/** Who is in it or waits for a place, the first to come first; for staff, those who left too. */
	public List<DepartureSeat> seats(String departureId, boolean everyone) {
		Criteria c = Criteria.where("departureId").is(departureId);
		return mongo.find(Query.query(everyone ? c : c.and("status").in(IN_IT)).with(Sort.by("statusAt", "_id")),
				DepartureSeat.class);
	}

	private List<String> travellers(String departureId) {
		return seats(departureId, false).stream().filter(s -> s.getStatus() == SeatStatus.JOINED).map(DepartureSeat::getUserId).toList();
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** Every field may be null. */
	public record StaffFilter(String q, HostType hostType, DepartureStatus status, String cooperativeId) {
	}

	public Page<Departure> staffPage(StaffFilter f, Pageable pageable) {
		Criteria c = new Criteria();
		if (f.hostType() != null) {
			c = c.and("hostType").is(f.hostType());
		}
		if (f.status() != null) {
			c = c.and("status").is(f.status());
		}
		if (f.cooperativeId() != null) {
			c = c.and("cooperativeId").is(validId(f.cooperativeId()));
		}
		if (f.q() != null && !f.q().isBlank()) {
			Pattern words = Pattern.compile(Pattern.quote(f.q().trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
			c = c.orOperator(Criteria.where("title").regex(words), Criteria.where("city").regex(words),
					Criteria.where("description").regex(words));
		}
		return page(c, pageable);
	}

	public DepartureDtos.StaffSummary summary() {
		List<Departure> all = mongo.find(Query.query(goingOn()), Departure.class);
		LocalDate soon = today().plusDays(7);
		return new DepartureDtos.StaffSummary(
				mongo.count(Query.query(Criteria.where("status").is(DepartureStatus.PROPOSED)), Departure.class),
				all.stream().filter(d -> d.getStatus() == DepartureStatus.OPEN).count(),
				all.stream().filter(d -> d.getStatus() == DepartureStatus.CONFIRMED).count(),
				all.stream().mapToLong(Departure::getPeopleCount).sum(),
				all.stream().filter(d -> d.getStatus() == DepartureStatus.OPEN && !d.getDecideBy().isAfter(soon)).count(),
				mongo.count(Query.query(Criteria.where("status").is(DepartureStatus.CANCELLED)), Departure.class));
	}

	/** Staff read a guide's first one. Approving again changes nothing. */
	public Departure approve(String id) {
		Departure d = require(id);
		if (d.getStatus() == DepartureStatus.OPEN || d.getStatus() == DepartureStatus.CONFIRMED) {
			return d;
		}
		if (d.getStatus() == DepartureStatus.CANCELLED || d.getDecideBy().isBefore(today())) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		return transactions.writeAgainOnConflict(() -> {
			Departure approved = mongo.findAndModify(
					Query.query(Criteria.where("_id").is(id).and("status").is(DepartureStatus.PROPOSED).and("version").is(d.getVersion())),
					change().set("status", DepartureStatus.OPEN).set("approvedAt", clock.instant()), RETURN_NEW,
					Departure.class);
			if (approved == null) {
				throw changedMeanwhile();
			}
			events.publishEvent(new DepartureEvents.Approved(approved));
			return approved;
		});
	}

	/** Off the site while staff look at something; who is in it stays in it. */
	public Departure pause(String id) {
		Departure d = require(id);
		if (d.getStatus() == DepartureStatus.CANCELLED || !clock.instant().isBefore(d.startAt())) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		return mongo.findAndModify(byId(id), change().set("pausedAt", clock.instant()), RETURN_NEW, Departure.class);
	}

	/** Places given back meanwhile go to those who wait. */
	public Departure resume(String id) {
		require(id);
		return transactions.writeAgainOnConflict(
				() -> letIn(mongo.findAndModify(byId(id), change().unset("pausedAt"), RETURN_NEW, Departure.class)));
	}

	/** Staff write a cooperative's departures, never a guide's: they can only cancel it. */
	public Departure requireOfCooperative(String id) {
		Departure d = require(id);
		if (d.getHostType() != HostType.COOPERATIVE) {
			throw new AppException(ErrorCode.DEPARTURE_GUIDE_ONLY);
		}
		return d;
	}

	public void remove(String id, String seatId) {
		require(id);
		DepartureSeat seat = mongo.findOne(
				Query.query(Criteria.where("_id").is(validId(seatId)).and("departureId").is(id)), DepartureSeat.class);
		if (seat == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Traveller not found");
		}
		if (seat.getStatus() == SeatStatus.REMOVED) {
			return;
		}
		if (!IN_IT.contains(seat.getStatus())) {
			throw changedMeanwhile();
		}
		transactions.writeAgainOnConflict(() -> {
			Departure left = giveBack(seat, SeatStatus.REMOVED);
			events.publishEvent(new DepartureEvents.Removed(left, seat.getUserId()));
			letIn(left);
			return null;
		});
	}

	// ── Inside ───────────────────────────────────────────────────────────────

	private void requireGoingOn(Departure d) {
		if (!isGoingOn(d)) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
	}

	private Optional<DepartureSeat> seat(String departureId, String userId) {
		return Optional.ofNullable(mongo.findOne(
				Query.query(Criteria.where("departureId").is(validId(departureId)).and("userId").is(userId)),
				DepartureSeat.class));
	}

	/** Only from the status it was read with: two changes at once cannot both count. */
	private static Query seatIn(DepartureSeat s) {
		return Query.query(Criteria.where("_id").is(s.getId()).and("status").is(s.getStatus()));
	}

	private Update change() {
		return new Update().set("updatedAt", clock.instant()).inc("version", 1);
	}

	private Page<Departure> page(Criteria c, Pageable pageable) {
		List<Departure> content = mongo.find(Query.query(c).with(pageable), Departure.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(Query.query(c), Departure.class));
	}

	private LocalDate today() {
		return LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE);
	}

	private static Query byId(String id) {
		return Query.query(Criteria.where("_id").is(id));
	}

	/** One that is no id finds nothing. */
	private static String validId(String id) {
		if (id == null || !ObjectId.isValid(id)) {
			throw notFound();
		}
		return id;
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Departure not found");
	}

	private static AppException changedMeanwhile() {
		return new AppException(ErrorCode.CONFLICT, "This changed meanwhile: reload the departure and try again");
	}
}
