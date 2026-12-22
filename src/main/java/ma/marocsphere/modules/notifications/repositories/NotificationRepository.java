package ma.marocsphere.modules.notifications.repositories;

import ma.marocsphere.modules.notifications.models.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NotificationRepository extends MongoRepository<Notification, String> {

	Page<Notification> findByUserId(String userId, Pageable pageable);

	Page<Notification> findByUserIdAndReadAtIsNull(String userId, Pageable pageable);

	long countByUserIdAndReadAtIsNull(String userId);

	long deleteByUserId(String userId);
}
