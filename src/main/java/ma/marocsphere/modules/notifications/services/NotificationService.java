package ma.marocsphere.modules.notifications.services;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.notifications.models.Notification;
import ma.marocsphere.modules.notifications.models.NotificationKind;
import ma.marocsphere.modules.notifications.repositories.NotificationRepository;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * A user's notifications (3.6): written by {@link NotificationProducers} when bookings and reviews
 * move, read and cleared by their owner. A closed account's notifications are deleted.
 */
@Service
public class NotificationService {

	private final NotificationRepository repository;
	private final MongoTemplate mongo;
	private final UserService users;
	private final Clock clock;

	public NotificationService(NotificationRepository repository, MongoTemplate mongo, UserService users, Clock clock) {
		this.repository = repository;
		this.mongo = mongo;
		this.users = users;
		this.clock = clock;
	}

	public Notification send(String userId, NotificationKind kind, String title, String message,
			Map<String, Object> data, String refType, String refId) {
		return repository.insert(new Notification(userId, kind, title, message, data, refType, refId));
	}

	public Page<Notification> page(String userId, boolean unreadOnly, Pageable pageable) {
		return unreadOnly ? repository.findByUserIdAndReadAtIsNull(userId, pageable)
				: repository.findByUserId(userId, pageable);
	}

	public long unreadCount(String userId) {
		return repository.countByUserIdAndReadAtIsNull(userId);
	}

	/** Reading it again keeps the first time. */
	public Notification markRead(String userId, String id) {
		Notification n = requireOwn(userId, id);
		if (n.getReadAt() == null) {
			n.setReadAt(clock.instant());
			n = repository.save(n);
		}
		return n;
	}

	/** @return how many were unread */
	public long markAllRead(String userId) {
		return mongo.updateMulti(Query.query(Criteria.where("userId").is(userId).and("readAt").is(null)),
				Update.update("readAt", clock.instant()), Notification.class).getModifiedCount();
	}

	public void delete(String userId, String id) {
		repository.delete(requireOwn(userId, id));
	}

	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			repository.deleteByUserId(event.userId());
		}
	}

	private Notification requireOwn(String userId, String id) {
		Optional<Notification> found = id == null || !ObjectId.isValid(id) ? Optional.empty() : repository.findById(id);
		return found.filter(n -> n.getUserId().equals(userId))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Notification not found"));
	}
}
