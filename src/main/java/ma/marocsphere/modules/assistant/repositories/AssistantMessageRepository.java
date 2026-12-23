package ma.marocsphere.modules.assistant.repositories;

import java.util.Optional;

import ma.marocsphere.modules.assistant.models.AssistantMessage;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AssistantMessageRepository extends MongoRepository<AssistantMessage, String> {

	Optional<AssistantMessage> findByIdAndClientId(String id, String clientId);

	void deleteByConversationId(String conversationId);

	void deleteByClientId(String clientId);
}
