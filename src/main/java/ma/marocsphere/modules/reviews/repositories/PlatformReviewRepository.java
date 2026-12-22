package ma.marocsphere.modules.reviews.repositories;

import java.util.Optional;

import ma.marocsphere.modules.reviews.models.PlatformReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PlatformReviewRepository extends MongoRepository<PlatformReview, String> {

	Optional<PlatformReview> findByUserId(String userId);

	Page<PlatformReview> findByStatus(PlatformReview.Status status, Pageable pageable);

	void deleteByUserId(String userId);
}
