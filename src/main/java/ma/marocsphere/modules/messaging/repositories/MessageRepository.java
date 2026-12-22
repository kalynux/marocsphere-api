package ma.marocsphere.modules.messaging.repositories;

import ma.marocsphere.modules.messaging.models.Message;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MessageRepository extends MongoRepository<Message, String> {
}
