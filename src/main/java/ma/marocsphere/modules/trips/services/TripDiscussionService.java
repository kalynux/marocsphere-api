package ma.marocsphere.modules.trips.services;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.community.services.BlockService;
import ma.marocsphere.modules.trips.events.TripEvents;
import ma.marocsphere.modules.trips.models.TripMember;
import ma.marocsphere.modules.trips.models.TripMemberStatus;
import ma.marocsphere.modules.trips.models.TripMessage;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** The private discussion of a travel group (D-212): its members only, and staff only for a message someone reported. */
@Service
public class TripDiscussionService {

	static final int DEFAULT_LIMIT = 50;

	static final int MAX_LIMIT = 100;

	private final MongoTemplate mongo;
	private final TripService trips;
	private final BlockService blocks;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public TripDiscussionService(MongoTemplate mongo, TripService trips, BlockService blocks,
			ApplicationEventPublisher events, Clock clock) {
		this.mongo = mongo;
		this.trips = trips;
		this.blocks = blocks;
		this.events = events;
		this.clock = clock;
	}

	public TripMessage send(String userId, String tripId, String body) {
		TripMember me = trips.requireActive(userId, tripId);
		// What MongoDB keeps, so that the answer and the next page say the same instant.
		Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
		TripMessage sent = mongo.insert(new TripMessage(tripId, me.getId(), userId, body.strip(), now));
		Set<String> apart = blocks.apartFrom(userId);
		Criteria others = Criteria.where("tripId").is(tripId).and("status").is(TripMemberStatus.MEMBER).and("_id")
			.ne(me.getId());
		if (!apart.isEmpty()) {
			others = others.and("userId").nin(apart);
		}
		List<String> firstUnread = mongo.find(Query.query(others), TripMember.class)
			.stream()
			.filter(m -> m.getUnread() == 0)
			.map(TripMember::getUserId)
			.toList();
		mongo.updateMulti(Query.query(others), new Update().inc("unread", 1), TripMember.class);
		if (!firstUnread.isEmpty()) {
			events.publishEvent(new TripEvents.MessageSent(trips.require(tripId), userId, firstUnread));
		}
		return sent;
	}

	/**
	 * Oldest first: the last ones, those before a message, or those after it (the apps ask again every few seconds).
	 * Without the messages of the people the reader blocked. Marks everything as read, except for older pages.
	 */
	public List<TripMessage> page(String userId, String tripId, String before, String after, Integer limit) {
		TripMember me = trips.requireMember(userId, tripId);
		if (before != null && after != null) {
			throw UserService.invalidField("before", "Give before or after, not both");
		}
		int size = limit == null ? DEFAULT_LIMIT : limit;
		if (size < 1 || size > MAX_LIMIT) {
			throw UserService.invalidField("limit", "limit is 1 to " + MAX_LIMIT);
		}
		Criteria c = Criteria.where("tripId").is(tripId);
		Set<String> blocked = blocks.blockedBy(userId);
		if (!blocked.isEmpty()) {
			c = c.and("senderUserId").nin(blocked);
		}
		if (after != null) {
			TripMessage cursor = cursor(tripId, after, "after");
			c = new Criteria().andOperator(c, new Criteria().orOperator(
					Criteria.where("createdAt").gt(cursor.getCreatedAt()),
					Criteria.where("createdAt").is(cursor.getCreatedAt()).and("_id").gt(new ObjectId(cursor.getId()))));
			List<TripMessage> next = mongo.find(Query.query(c).with(Sort.by("createdAt", "_id")).limit(size),
					TripMessage.class);
			markRead(me);
			return next;
		}
		if (before != null) {
			TripMessage cursor = cursor(tripId, before, "before");
			c = new Criteria().andOperator(c, new Criteria().orOperator(
					Criteria.where("createdAt").lt(cursor.getCreatedAt()),
					Criteria.where("createdAt").is(cursor.getCreatedAt()).and("_id").lt(new ObjectId(cursor.getId()))));
		}
		List<TripMessage> newestFirst = mongo.find(Query.query(c)
			.with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
			.limit(size), TripMessage.class);
		if (before == null) {
			markRead(me);
		}
		return newestFirst.reversed();
	}

	private void markRead(TripMember me) {
		if (me.getUnread() > 0) {
			mongo.updateFirst(Query.query(Criteria.where("_id").is(me.getId())), Update.update("unread", 0),
					TripMember.class);
		}
	}

	private TripMessage cursor(String tripId, String id, String field) {
		return find(id).filter(m -> m.getTripId().equals(tripId))
			.orElseThrow(() -> UserService.invalidField(field, "No message of this group has this id"));
	}

	// ── Reports ──────────────────────────────────────────────────────────────

	public Optional<TripMessage> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty()
				: Optional.ofNullable(mongo.findById(id, TripMessage.class));
	}

	/** One a member can read. @throws AppException NOT_FOUND else */
	public TripMessage messageOf(String userId, String id) {
		TripMessage m = find(id).filter(x -> !x.isHidden())
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Message not found"));
		trips.requireMember(userId, m.getTripId());
		return m;
	}

	/** Its members read that MarocSphere hid it. Hiding again changes nothing. */
	public void hide(String staffUserId, String id, String reason) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("hiddenAt").is(null)),
				new Update().set("hiddenAt", clock.instant()).set("hiddenReason", reason.trim())
					.set("hiddenBy", new ObjectId(staffUserId)),
				TripMessage.class);
	}
}
