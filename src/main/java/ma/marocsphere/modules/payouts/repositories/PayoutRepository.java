package ma.marocsphere.modules.payouts.repositories;

import ma.marocsphere.modules.payouts.models.Payout;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PayoutRepository extends MongoRepository<Payout, String> {
}
