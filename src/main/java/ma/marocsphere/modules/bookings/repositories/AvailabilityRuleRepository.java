package ma.marocsphere.modules.bookings.repositories;

import java.util.Optional;

import ma.marocsphere.modules.bookings.models.AvailabilityRule;
import ma.marocsphere.modules.bookings.models.OfferingType;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AvailabilityRuleRepository extends MongoRepository<AvailabilityRule, String> {

	Optional<AvailabilityRule> findByOfferingTypeAndOfferingId(OfferingType offeringType, String offeringId);
}
