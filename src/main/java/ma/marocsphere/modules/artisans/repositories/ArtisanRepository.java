package ma.marocsphere.modules.artisans.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.artisans.models.Artisan;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ArtisanRepository extends MongoRepository<Artisan, String> {

	Optional<Artisan> findByUserId(String userId);

	List<Artisan> findByUserIdIn(Collection<String> userIds);

	long countByCooperativeId(String cooperativeId);
}
