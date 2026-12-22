package ma.marocsphere.modules.messaging.repositories;

import java.util.Optional;

import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.ConversationType;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ConversationRepository extends MongoRepository<Conversation, String> {

	Optional<Conversation> findByTypeAndClientIdAndProviderTypeAndProviderId(ConversationType type, String clientId,
			ProviderType providerType, String providerId);

	Optional<Conversation> findByTypeAndRequesterUserIdAndOpenTrue(ConversationType type, String requesterUserId);
}
