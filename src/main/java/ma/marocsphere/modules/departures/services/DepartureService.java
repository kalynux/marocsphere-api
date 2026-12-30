package ma.marocsphere.modules.departures.services;

import java.time.Clock;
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
import ma.marocsphere.modules.departures.models.SeatStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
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

	/** Between the day to decide and the first one, at least: nobody learns on the eve that it is cancelled. */
	public static final int DAYS_TO_TELL = 2;

	public static final Sort SOONEST = Sort.by("startDate", "_id");

	private static final FindAndModifyOptions RETURN_NEW = FindAndModifyOptions.options().returnNew(true);

	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final GuideService guides;
	private final CooperativePageService cooperatives;
	private final ArtisanService artisans;
	private final BookingService bookings;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public DepartureService(MongoTemplate mongo, Transactions transactions, GuideService guides,
			CooperativePageService cooperatives, ArtisanService artisans, BookingService bookings,
			ApplicationEventPublisher events, Clock clock) {
		this.mongo = mongo;
		this.transactions = transactions;
		this.guides = guides;
		this.cooperatives = cooperatives;
		this.artisans = artisans;
		this.bookings = bookings;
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
		return new Criteria().andOperator(Criteria.where("startDate").gt(today()),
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

	public boolean isOnSite(Departure d) {
		return isGoingOn(d) && !hostsOnSite(d.getGuideId() == null ? List.of() : List.of(d.getGuideId()),
				d.getCooperativeId() == null ? List.of() : List.of(d.getCooperativeId()))
			.isEmpty();
	}

	/** Who joined it reads it whatever happened to it; the others only while it is on the site. */
	public Departure requireVisible(String viewerId, String id) {
		Departure d = require(id);
		boolean inIt = viewerId != null
				&& seat(id, viewerId).filter(s -> s.getStatus() == SeatStatus.JOINED).isPresent();
		if (!inIt && !isOnSite(d)) {
			throw notFound();
		}
		return d;
	}

	public boolean isGoingOn(Departure d) {
		return d.getStartDate().isAfter(today()) && (d.getStatus() == DepartureStatus.CONFIRMED
				|| d.getStatus() == DepartureStatus.OPEN && !d.getDecideBy().isBefore(today()));
	}

	public boolean isPast(Departure d) {
		return d.getEndDate().isBefore(today());
	}

	public Departure require(String id) {
		return Optional.ofNullable(mongo.findById(validId(id), Departure.class)).orElseThrow(DepartureService::notFound);
	}

	// ── The travellers ───────────────────────────────────────────────────────

	/** Those they are in, the ended and cancelled ones too. */
	public List<Departure> joinedBy(String userId) {
		List<String> ids = mongo
			.find(Query.query(Criteria.where("userId").is(userId).and("status").is(SeatStatus.JOINED)), DepartureSeat.class)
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
	 * Joining again changes nothing.
	 */
	public void join(String userId, String id, DepartureDtos.JoinRequest req) {
		Departure d = requireVisible(userId, id);
		DepartureSeat known = seat(id, userId).orElse(null);
		if (known != null && known.getStatus() == SeatStatus.JOINED) {
			return;
		}
		if (known != null && known.getStatus() == SeatStatus.REMOVED) {
			throw new AppException(ErrorCode.DEPARTURE_JOIN_REFUSED);
		}
		requireGoingOn(d);
		if (joinedBy(userId).stream().filter(this::isGoingOn).count() >= MAX_JOINED) {
			throw new AppException(ErrorCode.DEPARTURE_JOIN_LIMIT_REACHED);
		}
		DepartureSeat seat = new DepartureSeat(id, userId, req.people(), blankToNull(req.note()), clock.instant());
		try {
			transactions.writeAgainOnConflict(() -> {
				Departure joined = mongo.findAndModify(Query.query(new Criteria().andOperator(goingOn(),
						Criteria.where("_id").is(id).and("maxPeople").is(d.getMaxPeople()).and("peopleCount")
							.lte(d.getMaxPeople() - req.people()))),
						change().inc("peopleCount", req.people()), RETURN_NEW, Departure.class);
				if (joined == null) {
					throw new AppException(ErrorCode.DEPARTURE_FULL);
				}
				if (known == null) {
					mongo.insert(seat);
				}
				else if (mongo.updateFirst(seatIn(known), new Update().set("status", SeatStatus.JOINED)
					.set("people", seat.getPeople())
					.set("note", seat.getNote())
					.set("adultConfirmedAt", seat.getAdultConfirmedAt())
					.set("statusAt", seat.getStatusAt()), DepartureSeat.class).getModifiedCount() == 0) {
					throw changedMeanwhile();
				}
				events.publishEvent(new DepartureEvents.Joined(joined, req.people()));
				if (joined.getStatus() == DepartureStatus.OPEN && joined.getPeopleCount() >= joined.getMinPeople()) {
					confirm(joined, false);
				}
				return null;
			});
		}
		catch (DuplicateKeyException ex) {
			// Joined twice at once: the other one counts.
		}
	}

	/** Free until it starts. It stays confirmed: the host decides what to do with the people who are left. */
	public void leave(String userId, String id) {
		DepartureSeat seat = seat(id, userId).orElseThrow(DepartureService::notFound);
		if (seat.getStatus() != SeatStatus.JOINED) {
			return;
		}
		Departure d = require(id);
		if (d.getStatus() == DepartureStatus.CANCELLED || !clock.instant().isBefore(d.startAt())) {
			throw new AppException(ErrorCode.DEPARTURE_CLOSED);
		}
		transactions.writeAgainOnConflict(() -> {
			events.publishEvent(new DepartureEvents.Left(giveBack(seat, SeatStatus.LEFT), seat.getPeople()));
			return null;
		});
	}

	private Departure giveBack(DepartureSeat seat, SeatStatus status) {
		if (mongo.updateFirst(seatIn(seat), new Update().set("status", status).set("statusAt", clock.instant()),
				DepartureSeat.class)
			.getModifiedCount() == 0) {
			throw changedMeanwhile();
		}
		return mongo.findAndModify(byId(seat.getDepartureId()), change().inc("peopleCount", -seat.getPeople()), RETURN_NEW,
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
		return writeWithItsTime(() -> mongo.save(d));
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
		if (!req.decideBy().equals(d.getDecideBy()) && req.decideBy().isBefore(today())) {
			throw UserService.invalidField("decideBy", "The day to decide is today or later");
		}
		if (req.decideBy().isAfter(req.startDate().minusDays(DAYS_TO_TELL))) {
			throw UserService.invalidField("decideBy",
					"The day to decide is at least " + DAYS_TO_TELL + " days before the first one");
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
				events.publishEvent(new DepartureEvents.Cancelled(cancelled, travellers(cancelled.getId())));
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
				mongo.updateFirst(byId(seat.getDepartureId()), change().inc("peopleCount", -seat.getPeople()), Departure.class);
			}
		}
	}

	/** Who is in it, the first to join first; for staff, those who left too. */
	public List<DepartureSeat> seats(String departureId, boolean everyone) {
		Criteria c = Criteria.where("departureId").is(departureId);
		return mongo.find(Query.query(everyone ? c : c.and("status").is(SeatStatus.JOINED)).with(Sort.by("statusAt", "_id")),
				DepartureSeat.class);
	}

	private List<String> travellers(String departureId) {
		return seats(departureId, false).stream().map(DepartureSeat::getUserId).toList();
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
		if (seat.getStatus() != SeatStatus.JOINED) {
			throw changedMeanwhile();
		}
		transactions.writeAgainOnConflict(() -> {
			events.publishEvent(new DepartureEvents.Removed(giveBack(seat, SeatStatus.REMOVED), seat.getUserId()));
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
