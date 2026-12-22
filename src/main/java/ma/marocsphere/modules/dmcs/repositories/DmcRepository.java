package ma.marocsphere.modules.dmcs.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.dmcs.models.Dmc;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface DmcRepository extends MongoRepository<Dmc, String> {

	Optional<Dmc> findByUserId(String userId);

	List<Dmc> findByUserIdIn(Collection<String> userIds);
}
