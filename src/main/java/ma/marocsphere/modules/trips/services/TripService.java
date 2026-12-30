package ma.marocsphere.modules.trips.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.community.services.BlockService;
import ma.marocsphere.modules.community.services.InterestGroupService;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.trips.dto.TripDtos;
import ma.marocsphere.modules.trips.events.TripEvents;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripMember;
import ma.marocsphere.modules.trips.models.TripMemberStatus;
import ma.marocsphere.modules.trips.models.TripStatus;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.repositories.UserRepository;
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
 * The travel groups and who is in them (D-212). A traveller opens one, others ask, the organiser accepts: nobody is
 * ever added without saying yes, not even by support. A place is taken in the same transaction as the acceptance, so
 * that a group never holds more people than its places.
 */
@Service
public class TripService {

	/** Groups one traveller may have open at once. */
	public static final int MAX_OPEN = 5;

	/** Requests one traveller may have waiting at once. */
	public static final int MAX_WAITING = 10;

	/** A request older than this is one the organiser forgot. */
	static final Duration ANSWER_EXPECTED = Duration.ofDays(2);

	/** The first to leave comes first. */
	public static final Sort SOONEST = Sort.by("startDate", "_id");

	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final BlockService blocks;
	private final InterestGroupService interests;
	private final UserRepository users;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public TripService(MongoTemplate mongo, Transactions transactions, BlockService blocks,
			InterestGroupService interests, UserRepository users, ApplicationEventPublisher events, Clock clock) {
		this.mongo = mongo;
		this.transactions = transactions;
		this.blocks = blocks;
		this.interests = interests;
		this.users = users;
		this.events = events;
		this.clock = clock;
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	/** Every field may be null. {@code from} and {@code to}: the trips of which one day at least is in between. */
	public record Filter(String city, LocalDate from, LocalDate to, String language, String interestGroupId) {
	}

	private Criteria listed() {
		return Criteria.where("status").is(TripStatus.OPEN).and("organiserEnabled").is(true).and("hiddenAt").is(null);
	}

	/** The groups to join, a trip that ended left out. {@code viewerId} null: a visitor. */
	public Page<TripGroup> page(String viewerId, Filter f, Pageable pageable) {
		if (f.from() != null && f.to() != null && f.to().isBefore(f.from())) {
			throw UserService.invalidField("to", "to is not before from");
		}
		LocalDate today = today();
		Criteria c = listed().and("endDate").gte(f.from() == null || f.from().isBefore(today) ? today : f.from());
		if (f.to() != null) {
			c = c.and("startDate").lte(f.to());
		}
		if (f.city() != null && !f.city().isBlank()) {
			c = c.and("cityKey").is(NameKey.of(f.city()));
		}
		if (f.language() != null && !f.language().isBlank()) {
			c = c.and("languages").is(f.language().trim());
		}
		if (f.interestGroupId() != null) {
			c = c.and("interestGroupId").is(interests.requireOpen(f.interestGroupId()).getId());
		}
		Set<String> apart = blocks.apartFrom(viewerId);
		if (!apart.isEmpty()) {
			c = c.and("organiserUserId").nin(apart);
		}
		return page(c, pageable);
	}

	/** The groups they organise, are in, asked for or are invited to. */
	public List<TripGroup> mine(String userId) {
		List<String> tripIds = mongo.find(Query.query(Criteria.where("userId").is(userId).and("status")
			.in(TripMemberStatus.MEMBER, TripMemberStatus.REQUESTED, TripMemberStatus.INVITED)), TripMember.class)
			.stream()
			.map(TripMember::getTripId)
			.toList();
		return mongo.find(Query.query(Criteria.where("_id").in(tripIds)).with(SOONEST.descending()), TripGroup.class);
	}

	/** Who is in it, asked or is invited sees it whatever happened to it; the others only while it can be joined. */
	public TripGroup requireVisible(String viewerId, String id) {
		TripGroup trip = find(id).orElseThrow(TripService::notFound);
		TripMemberStatus status = viewerId == null ? null
				: member(id, viewerId).map(TripMember::getStatus).orElse(null);
		if (status == TripMemberStatus.MEMBER || status == TripMemberStatus.REQUESTED
				|| status == TripMemberStatus.INVITED) {
			return trip;
		}
		if (!isListed(trip) || blocks.apartFrom(viewerId).contains(trip.getOrganiserUserId())) {
			throw notFound();
		}
		return trip;
	}

	public boolean isListed(TripGroup t) {
		return t.getStatus() == TripStatus.OPEN && t.isOrganiserEnabled() && !t.isHidden() && !isPast(t);
	}

	public boolean isPast(TripGroup t) {
		return t.getEndDate().isBefore(today());
	}

	public Optional<TripGroup> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty()
				: Optional.ofNullable(mongo.findById(id, TripGroup.class));
	}

	/** Where this person stands in each of these groups, by group id. */
	public Map<String, TripMember> membershipsOf(String userId, Collection<String> tripIds) {
		return userId == null || tripIds.isEmpty() ? Map.of()
				: mongo.find(Query.query(Criteria.where("userId").is(userId).and("tripId").in(tripIds)),
						TripMember.class)
					.stream()
					.collect(Collectors.toMap(TripMember::getTripId, m -> m));
	}

	/** Their own place in the group. @throws AppException NOT_FOUND when they are not in it */
	public TripMember requireMember(String userId, String tripId) {
		return member(tripId, userId).filter(m -> m.getStatus() == TripMemberStatus.MEMBER)
			.orElseThrow(TripService::notFound);
	}

	/** In a group that still goes on: what a member needs to write in it. */
	public TripMember requireActive(String userId, String tripId) {
		TripMember member = requireMember(userId, tripId);
		requireGoingOn(find(tripId).orElseThrow(TripService::notFound));
		return member;
	}

	/** The members, the organiser first; for the organiser, the people who asked and those invited too. */
	public List<TripMember> members(String userId, String tripId) {
		TripMember me = requireMember(userId, tripId);
		Criteria c = Criteria.where("tripId").is(tripId);
		c = me.isOrganiser()
				? c.and("status").in(TripMemberStatus.MEMBER, TripMemberStatus.REQUESTED, TripMemberStatus.INVITED)
				: c.and("status").is(TripMemberStatus.MEMBER);
		return mongo.find(Query.query(c).with(MEMBERS), TripMember.class);
	}

	private static final Sort MEMBERS = Sort.by(Sort.Order.desc("organiser"), Sort.Order.asc("statusAt"),
			Sort.Order.asc("_id"));

	// ── The organiser ────────────────────────────────────────────────────────

	public TripGroup create(String userId, TripDtos.TripRequest req) {
		if (mongo.count(Query.query(Criteria.where("organiserUserId").is(userId).and("status").is(TripStatus.OPEN)
			.and("endDate").gte(today())), TripGroup.class) >= MAX_OPEN) {
			throw new AppException(ErrorCode.TRIP_LIMIT_REACHED);
		}
		if (req.startDate().isBefore(today())) {
			throw UserService.invalidField("startDate", "The trip starts today or later");
		}
		TripGroup trip = new TripGroup(userId);
		apply(trip, req);
		Instant now = clock.instant();
		return transactions.write(() -> {
			TripGroup saved = mongo.insert(trip);
			mongo.insert(new TripMember(saved.getId(), userId, TripMemberStatus.MEMBER, true, null, now, now));
			return saved;
		});
	}

	public TripGroup update(String userId, String id, TripDtos.TripRequest req) {
		TripGroup trip = requireOrganised(userId, id);
		requireGoingOn(trip);
		if (req.places() < trip.getMemberCount()) {
			throw UserService.invalidField("places", "There are already " + trip.getMemberCount() + " people in this group");
		}
		String cityBefore = trip.getCityKey();
		LocalDate startBefore = trip.getStartDate();
		LocalDate endBefore = trip.getEndDate();
		apply(trip, req);
		boolean moved = !trip.getCityKey().equals(cityBefore) || !trip.getStartDate().equals(startBefore)
				|| !trip.getEndDate().equals(endBefore);
		try {
			return transactions.write(() -> {
				TripGroup saved = mongo.save(trip);
				List<String> others = moved ? otherMembers(saved) : List.of();
				if (!others.isEmpty()) {
					mongo.updateMulti(Query.query(Criteria.where("tripId").is(id).and("status").is(TripMemberStatus.MEMBER)
						.and("organiser").is(false)), Update.update("changeToAccept", true), TripMember.class);
					events.publishEvent(new TripEvents.Changed(saved, others));
				}
				return saved;
			});
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The group changed meanwhile: reload it and try again");
		}
	}

	private void apply(TripGroup trip, TripDtos.TripRequest req) {
		if (req.endDate().isBefore(req.startDate())) {
			throw UserService.invalidField("endDate", "The trip ends on its first day or later");
		}
		if (ChronoUnit.DAYS.between(req.startDate(), req.endDate()) >= ItineraryDtos.MAX_DAYS) {
			throw UserService.invalidField("endDate", "A trip has at most " + ItineraryDtos.MAX_DAYS + " days");
		}
		if (req.endDate().isBefore(today()) || req.startDate().isAfter(today().plusYears(2))) {
			throw UserService.invalidField("startDate", "The trip is in the two years to come");
		}
		trip.setTitle(req.title().strip());
		trip.setDescription(blankToNull(req.description()));
		trip.setCity(req.city().strip());
		trip.setStartDate(req.startDate());
		trip.setEndDate(req.endDate());
		trip.setPlaces(req.places());
		trip.setLanguages(req.languages() == null ? List.of() : req.languages().stream().distinct().toList());
		String interest = blankToNull(req.interestGroupId());
		trip.setInterestGroupId(interest == null ? null : interests.requireOpen(interest).getId());
	}

	/** For good: nobody joins or writes any more. Closing again changes nothing. */
	public TripGroup close(String userId, String id) {
		TripGroup trip = requireOrganised(userId, id);
		if (trip.getStatus() == TripStatus.CLOSED) {
			return trip;
		}
		return transactions.writeAgainOnConflict(() -> {
			TripGroup closed = mongo.findAndModify(byId(id), change().set("status", TripStatus.CLOSED), RETURN_NEW,
					TripGroup.class);
			events.publishEvent(new TripEvents.Closed(closed, otherMembers(closed)));
			return closed;
		});
	}

	/** Another member organises it from now on; the organiser stays in it as a member, and may leave. */
	public void give(String userId, String id, String memberId) {
		TripGroup trip = requireOrganised(userId, id);
		requireGoingOn(trip);
		TripMember next = requireOther(id, memberId);
		requireStatus(next, TripMemberStatus.MEMBER);
		if (!users.findById(next.getUserId()).map(User::isEnabled).orElse(false)) {
			throw new AppException(ErrorCode.TRIP_REQUEST_REFUSED);
		}
		transactions.writeAgainOnConflict(() -> {
			TripGroup given = mongo.findAndModify(
					Query.query(Criteria.where("_id").is(id).and("organiserUserId").is(new ObjectId(userId))),
					change().set("organiserUserId", new ObjectId(next.getUserId())).set("organiserEnabled", true), RETURN_NEW,
					TripGroup.class);
			if (given == null || mongo.updateFirst(memberIn(next), new Update().set("organiser", true)
				.set("changeToAccept", false), TripMember.class).getModifiedCount() == 0) {
				throw changedMeanwhile();
			}
			mongo.updateFirst(Query.query(Criteria.where("tripId").is(id).and("userId").is(userId)),
					Update.update("organiser", false), TripMember.class);
			events.publishEvent(new TripEvents.Given(given));
			return null;
		});
	}

	/** The members the organiser tells things to. */
	private List<String> otherMembers(TripGroup trip) {
		return mongo.find(Query.query(Criteria.where("tripId").is(trip.getId()).and("status").is(TripMemberStatus.MEMBER)
			.and("organiser").is(false)), TripMember.class).stream().map(TripMember::getUserId).toList();
	}

	/** @throws AppException TRIP_FULL when the last place was taken meanwhile */
	public void accept(String userId, String id, String memberId) {
		TripGroup trip = requireOrganised(userId, id);
		requireGoingOn(trip);
		TripMember asked = requireOther(id, memberId);
		if (asked.getStatus() == TripMemberStatus.MEMBER) {
			return;
		}
		requireStatus(asked, TripMemberStatus.REQUESTED);
		enter(trip, asked, new TripEvents.Answered(trip, asked.getUserId(), TripMemberStatus.MEMBER));
	}

	public void decline(String userId, String id, String memberId) {
		TripGroup trip = requireOrganised(userId, id);
		TripMember asked = requireOther(id, memberId);
		requireStatus(asked, TripMemberStatus.REQUESTED);
		move(asked, TripMemberStatus.DECLINED);
		events.publishEvent(new TripEvents.Answered(trip, asked.getUserId(), TripMemberStatus.DECLINED));
	}

	/** Out of the group, and they cannot ask again. What they wrote stays. */
	public void remove(String userId, String id, String memberId) {
		remove(requireOrganised(userId, id), requireOther(id, memberId));
	}

	private void remove(TripGroup trip, TripMember member) {
		if (member.getStatus() == TripMemberStatus.REMOVED) {
			return;
		}
		requireStatus(member, TripMemberStatus.MEMBER);
		out(member, TripMemberStatus.REMOVED);
		events.publishEvent(new TripEvents.Answered(trip, member.getUserId(), TripMemberStatus.REMOVED));
	}

	// ── The others ───────────────────────────────────────────────────────────

	/** Asking again while the organiser has not answered changes nothing. */
	public TripMember request(String userId, String id, TripDtos.JoinRequest req) {
		TripGroup trip = requireVisible(userId, id);
		TripMember mine = member(id, userId).orElse(null);
		if (mine != null && (mine.getStatus() == TripMemberStatus.MEMBER || mine.getStatus() == TripMemberStatus.REQUESTED)) {
			return mine;
		}
		if (mine != null && (mine.getStatus() == TripMemberStatus.REMOVED || mine.getStatus() == TripMemberStatus.DECLINED)) {
			throw new AppException(ErrorCode.TRIP_REQUEST_REFUSED);
		}
		requireRoom(trip);
		if (mongo.count(Query.query(Criteria.where("userId").is(userId).and("status").is(TripMemberStatus.REQUESTED)),
				TripMember.class) >= MAX_WAITING) {
			throw new AppException(ErrorCode.TRIP_REQUEST_LIMIT_REACHED);
		}
		Instant now = clock.instant();
		String note = blankToNull(req.note());
		TripMember asked;
		if (mine == null) {
			try {
				asked = transactions.write(() -> {
					TripMember inserted = mongo
						.insert(new TripMember(id, userId, TripMemberStatus.REQUESTED, false, note, now, now));
					events.publishEvent(new TripEvents.Requested(trip, inserted));
					return inserted;
				});
			}
			catch (DuplicateKeyException | OptimisticLockingFailureException ex) {
				// Asked twice at once: the other request counts, and told the organiser.
				return member(id, userId).orElseThrow(TripService::notFound);
			}
		}
		else {
			asked = transactions.writeAgainOnConflict(() -> {
				TripMember again = mongo.findAndModify(memberIn(mine),
						new Update().set("status", TripMemberStatus.REQUESTED).set("note", note).set("adultConfirmedAt", now)
							.set("statusAt", now).set("unread", 0).set("changeToAccept", false),
						RETURN_NEW, TripMember.class);
				if (again == null) {
					throw changedMeanwhile();
				}
				events.publishEvent(new TripEvents.Requested(trip, again));
				return again;
			});
		}
		return asked;
	}

	/** Their yes to support's invitation: they are in at once. */
	public void acceptInvitation(String userId, String id) {
		TripGroup trip = find(id).orElseThrow(TripService::notFound);
		TripMember mine = member(id, userId).orElseThrow(TripService::notFound);
		if (mine.getStatus() == TripMemberStatus.MEMBER) {
			return;
		}
		requireStatus(mine, TripMemberStatus.INVITED);
		requireGoingOn(trip);
		mongo.updateFirst(memberIn(mine), Update.update("adultConfirmedAt", clock.instant()), TripMember.class);
		enter(trip, mine, null);
	}

	/** They still come, after the city or the dates changed. */
	public void acceptChange(String userId, String id) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(requireMember(userId, id).getId())),
				Update.update("changeToAccept", false), TripMember.class);
	}

	/** Leaves the group, takes the request back or refuses the invitation. */
	public void leave(String userId, String id) {
		TripMember mine = member(id, userId).orElseThrow(TripService::notFound);
		if (mine.isOrganiser()) {
			throw new AppException(ErrorCode.TRIP_ORGANISER_STAYS);
		}
		switch (mine.getStatus()) {
			case MEMBER -> {
				out(mine, TripMemberStatus.LEFT);
				find(id).ifPresent(trip -> events.publishEvent(new TripEvents.MemberLeft(trip)));
			}
			case REQUESTED, INVITED -> move(mine, TripMemberStatus.LEFT);
			case LEFT, DECLINED, REMOVED -> {
			}
		}
	}

	/** From the group itself: the apps never need another person's account id. */
	public void block(String userId, String id, String memberId) {
		requireMember(userId, id);
		TripMember other = mongo.findOne(Query.query(Criteria.where("_id").is(validId(memberId)).and("tripId").is(id)),
				TripMember.class);
		if (other == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Member not found");
		}
		blocks.blockPerson(userId, other.getUserId());
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** Every field may be null. {@code waiting}: with a request the organiser forgot. */
	public record StaffFilter(String q, Boolean hidden, TripStatus status, boolean waiting) {
	}

	public Page<TripGroup> staffPage(StaffFilter f, Pageable pageable) {
		Criteria c = new Criteria();
		if (f.status() != null) {
			c = c.and("status").is(f.status());
		}
		if (f.hidden() != null) {
			c = f.hidden() ? c.and("hiddenAt").ne(null) : c.and("hiddenAt").is(null);
		}
		if (f.waiting()) {
			c = c.and("_id").in(forgotten());
		}
		if (f.q() != null && !f.q().isBlank()) {
			Pattern words = Pattern.compile(Pattern.quote(f.q().trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
			c = c.orOperator(Criteria.where("title").regex(words), Criteria.where("city").regex(words),
					Criteria.where("description").regex(words));
		}
		return page(c, pageable);
	}

	public TripGroup require(String id) {
		return find(id).orElseThrow(TripService::notFound);
	}

	public List<TripMember> staffMembers(String id) {
		require(id);
		return mongo.find(Query.query(Criteria.where("tripId").is(id)).with(MEMBERS), TripMember.class);
	}

	/** How many people wait for an answer, by group. */
	public Map<String, Long> requests(Collection<String> tripIds) {
		return mongo.find(Query.query(Criteria.where("tripId").in(tripIds).and("status").is(TripMemberStatus.REQUESTED)),
				TripMember.class)
			.stream()
			.collect(Collectors.groupingBy(TripMember::getTripId, Collectors.counting()));
	}

	public TripDtos.StaffSummary summary() {
		List<TripGroup> open = mongo.find(Query.query(listed().and("endDate").gte(today())), TripGroup.class);
		Set<String> forgotten = Set.copyOf(forgotten());
		return new TripDtos.StaffSummary(open.size(), open.stream().mapToLong(TripGroup::getMemberCount).sum(),
				open.stream().filter(t -> forgotten.contains(t.getId())).count(),
				open.stream().filter(t -> t.getMemberCount() == 1).count(),
				mongo.count(Query.query(Criteria.where("hiddenAt").ne(null)), TripGroup.class));
	}

	private List<String> forgotten() {
		return mongo.find(Query.query(Criteria.where("status").is(TripMemberStatus.REQUESTED).and("statusAt")
			.lt(clock.instant().minus(ANSWER_EXPECTED))), TripMember.class)
			.stream()
			.map(TripMember::getTripId)
			.distinct()
			.toList();
	}

	/** Off the site, and its discussion closed, until {@link #unhide}. Again with another reason replaces the reason. */
	public TripGroup hide(String staffUserId, String id, String reason) {
		TripGroup trip = require(id);
		String why = reason.trim();
		if (trip.isHidden() && why.equals(trip.getHiddenReason())) {
			return trip;
		}
		return moderate(id, change().set("hiddenAt", trip.isHidden() ? trip.getHiddenAt() : clock.instant())
			.set("hiddenReason", why).set("hiddenBy", new ObjectId(staffUserId)));
	}

	public TripGroup unhide(String id) {
		TripGroup trip = require(id);
		return trip.isHidden() ? moderate(id, change().unset("hiddenAt").unset("hiddenReason").unset("hiddenBy")) : trip;
	}

	private TripGroup moderate(String id, Update update) {
		TripGroup changed = mongo.findAndModify(byId(id), update, RETURN_NEW, TripGroup.class);
		if (changed == null) {
			throw notFound();
		}
		List<String> everyone = new ArrayList<>(otherMembers(changed));
		everyone.add(changed.getOrganiserUserId());
		events.publishEvent(new TripEvents.Moderated(changed, everyone));
		return changed;
	}

	/** They read the invitation and answer: nobody is put in a group. Inviting again changes nothing. */
	public void invite(String id, String email) {
		TripGroup trip = require(id);
		requireRoom(trip);
		User person = users.findByEmail(User.normaliseEmail(email))
			.filter(u -> u.getRole() == Role.CLIENT && u.isEnabled())
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "No traveller has this email address"));
		if (blocks.apartFrom(person.getId()).contains(trip.getOrganiserUserId())) {
			throw new AppException(ErrorCode.TRIP_REQUEST_REFUSED);
		}
		TripMember known = member(id, person.getId()).orElse(null);
		Instant now = clock.instant();
		if (known == null) {
			try {
				transactions.write(() -> {
					mongo.insert(new TripMember(id, person.getId(), TripMemberStatus.INVITED, false, null, null, now));
					events.publishEvent(new TripEvents.Answered(trip, person.getId(), TripMemberStatus.INVITED));
					return null;
				});
			}
			catch (DuplicateKeyException | OptimisticLockingFailureException ex) {
				throw changedMeanwhile();
			}
		}
		else if (known.getStatus() == TripMemberStatus.LEFT) {
			transactions.writeAgainOnConflict(() -> {
				move(known, TripMemberStatus.INVITED);
				events.publishEvent(new TripEvents.Answered(trip, person.getId(), TripMemberStatus.INVITED));
				return null;
			});
		}
		else if (known.getStatus() == TripMemberStatus.DECLINED || known.getStatus() == TripMemberStatus.REMOVED) {
			throw new AppException(ErrorCode.TRIP_REQUEST_REFUSED);
		}
	}

	public void staffRemove(String id, String memberId) {
		remove(require(id), requireOther(id, memberId));
	}

	// ── Inside ───────────────────────────────────────────────────────────────

	private static final FindAndModifyOptions RETURN_NEW = FindAndModifyOptions.options().returnNew(true);

	/** Takes a place and makes them a member, both or neither. */
	private void enter(TripGroup trip, TripMember member, Object event) {
		transactions.writeAgainOnConflict(() -> {
			if (mongo.updateFirst(
					Query.query(Criteria.where("_id").is(trip.getId()).and("status").is(TripStatus.OPEN).and("hiddenAt").is(null)
						.and("memberCount").lt(trip.getPlaces()).and("places").is(trip.getPlaces())),
					change().inc("memberCount", 1), TripGroup.class)
				.getModifiedCount() == 0) {
				throw new AppException(ErrorCode.TRIP_FULL);
			}
			move(member, TripMemberStatus.MEMBER);
			if (event != null) {
				events.publishEvent(event);
			}
			return null;
		});
	}

	private void out(TripMember member, TripMemberStatus status) {
		transactions.writeAgainOnConflict(() -> {
			move(member, status);
			mongo.updateFirst(byId(member.getTripId()), change().inc("memberCount", -1), TripGroup.class);
			return null;
		});
	}

	/** Only from the status it was read with: two answers at once cannot both count. */
	private void move(TripMember member, TripMemberStatus status) {
		if (mongo.updateFirst(memberIn(member),
				new Update().set("status", status).set("statusAt", clock.instant()).set("unread", 0)
					.set("changeToAccept", false), TripMember.class)
			.getModifiedCount() == 0) {
			throw changedMeanwhile();
		}
	}

	private static Query memberIn(TripMember m) {
		return Query.query(Criteria.where("_id").is(m.getId()).and("status").is(m.getStatus()));
	}

	private Update change() {
		return new Update().set("updatedAt", clock.instant()).inc("version", 1);
	}

	private TripGroup requireOrganised(String userId, String id) {
		return find(id).filter(t -> t.getOrganiserUserId().equals(userId)).orElseThrow(TripService::notFound);
	}

	private Optional<TripMember> member(String tripId, String userId) {
		return Optional.ofNullable(mongo.findOne(
				Query.query(Criteria.where("tripId").is(validId(tripId)).and("userId").is(userId)), TripMember.class));
	}

	private TripMember requireOther(String tripId, String memberId) {
		TripMember found = mongo.findOne(
				Query.query(Criteria.where("_id").is(validId(memberId)).and("tripId").is(tripId).and("organiser").is(false)),
				TripMember.class);
		if (found == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Member not found");
		}
		return found;
	}

	private static void requireStatus(TripMember m, TripMemberStatus status) {
		if (m.getStatus() != status) {
			throw changedMeanwhile();
		}
	}

	private void requireGoingOn(TripGroup t) {
		if (t.getStatus() != TripStatus.OPEN || t.isHidden() || isPast(t)) {
			throw new AppException(ErrorCode.TRIP_CLOSED);
		}
	}

	private void requireRoom(TripGroup t) {
		requireGoingOn(t);
		if (t.getMemberCount() >= t.getPlaces()) {
			throw new AppException(ErrorCode.TRIP_FULL);
		}
	}

	private Page<TripGroup> page(Criteria c, Pageable pageable) {
		List<TripGroup> content = mongo.find(Query.query(c).with(pageable), TripGroup.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(Query.query(c), TripGroup.class));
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

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Travel group not found");
	}

	private static AppException changedMeanwhile() {
		return new AppException(ErrorCode.CONFLICT, "This changed meanwhile: reload the group and try again");
	}
}
