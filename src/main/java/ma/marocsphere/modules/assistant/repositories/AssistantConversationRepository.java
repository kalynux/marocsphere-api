package ma.marocsphere.modules.assistant.repositories;

import java.util.Optional;

import ma.marocsphere.modules.assistant.models.AssistantConversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AssistantConversationRepository extends MongoRepository<AssistantConversation, String> {

	Page<AssistantConversation> findByClientId(String clientId, Pageable pageable);

	Optional<AssistantConversation> findByIdAndClientId(String id, String clientId);

	void deleteByClientId(String clientId);
}
