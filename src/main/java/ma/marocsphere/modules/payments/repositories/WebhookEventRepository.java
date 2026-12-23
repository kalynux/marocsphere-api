package ma.marocsphere.modules.payments.repositories;

import ma.marocsphere.modules.payments.models.WebhookEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface WebhookEventRepository extends MongoRepository<WebhookEvent, String> {
}
