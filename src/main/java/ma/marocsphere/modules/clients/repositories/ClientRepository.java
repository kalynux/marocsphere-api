package ma.marocsphere.modules.clients.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.clients.models.Client;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ClientRepository extends MongoRepository<Client, String> {

	Optional<Client> findByUserId(String userId);

	List<Client> findByUserIdIn(Collection<String> userIds);
}
