package ma.marocsphere.modules.guides.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.guides.models.Guide;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface GuideRepository extends MongoRepository<Guide, String> {

	Optional<Guide> findByUserId(String userId);

	List<Guide> findByUserIdIn(Collection<String> userIds);
}
