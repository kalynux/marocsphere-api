package ma.marocsphere.modules.cooperatives.repositories;

import java.util.Optional;

import ma.marocsphere.modules.cooperatives.models.Cooperative;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CooperativeRepository extends MongoRepository<Cooperative, String> {

	Optional<Cooperative> findByNameKey(String nameKey);
}
