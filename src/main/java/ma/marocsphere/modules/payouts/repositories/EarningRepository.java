package ma.marocsphere.modules.payouts.repositories;

import java.util.Optional;

import ma.marocsphere.modules.payouts.models.Earning;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EarningRepository extends MongoRepository<Earning, String> {

	Optional<Earning> findBySourceTypeAndSourceId(Earning.SourceType type, String id);
}
