package ma.marocsphere.modules.support.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.support.models.SupportAgent;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SupportAgentRepository extends MongoRepository<SupportAgent, String> {

	Optional<SupportAgent> findByUserId(String userId);

	List<SupportAgent> findByUserIdIn(Collection<String> userIds);
}
