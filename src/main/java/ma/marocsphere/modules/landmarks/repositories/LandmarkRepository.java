package ma.marocsphere.modules.landmarks.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.landmarks.models.Landmark;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface LandmarkRepository extends MongoRepository<Landmark, String> {

	Optional<Landmark> findByNameKeyAndZoneKey(String nameKey, String zoneKey);

	List<Landmark> findByNameKeyIn(Collection<String> nameKeys);
}
