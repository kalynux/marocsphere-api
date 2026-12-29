package ma.marocsphere.modules.itineraries.repositories;

import java.util.Optional;

import ma.marocsphere.modules.itineraries.models.Itinerary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ItineraryRepository extends MongoRepository<Itinerary, String> {

	Page<Itinerary> findByClientId(String clientId, Pageable pageable);

	Optional<Itinerary> findByIdAndClientId(String id, String clientId);

	Optional<Itinerary> findByShareToken(String shareToken);

	long countByClientId(String clientId);

	void deleteByClientId(String clientId);
}
