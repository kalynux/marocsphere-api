package ma.marocsphere.modules.payments.repositories;

import java.util.Optional;

import ma.marocsphere.modules.payments.models.Payment;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PaymentRepository extends MongoRepository<Payment, String> {

	Optional<Payment> findByProviderIntentId(String providerIntentId);

	Optional<Payment> findByClientSecret(String clientSecret);
}
