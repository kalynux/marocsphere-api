package ma.marocsphere.modules.reviews.repositories;

import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.reviews.models.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewRepository extends MongoRepository<Review, String> {

	Optional<Review> findByClientIdAndTargetTypeAndTargetId(String clientId, ProviderType targetType, String targetId);

	List<Review> findByClientId(String clientId);
}
