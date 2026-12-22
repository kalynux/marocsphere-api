package ma.marocsphere.modules.artisans.repositories;

import java.util.Optional;

import ma.marocsphere.modules.artisans.models.Artisan;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ArtisanRepository extends MongoRepository<Artisan, String> {

	Optional<Artisan> findByUserId(String userId);
}
