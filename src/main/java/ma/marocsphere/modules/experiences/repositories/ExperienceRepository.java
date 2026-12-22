package ma.marocsphere.modules.experiences.repositories;

import ma.marocsphere.modules.experiences.models.Experience;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ExperienceRepository extends MongoRepository<Experience, String> {
}
