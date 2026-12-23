package ma.marocsphere.modules.payouts.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.models.PayoutAccount;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PayoutAccountRepository extends MongoRepository<PayoutAccount, String> {

	Optional<PayoutAccount> findByBeneficiaryTypeAndBeneficiaryId(ProviderType type, String beneficiaryId);

	List<PayoutAccount> findByBeneficiaryIdIn(Collection<String> beneficiaryIds);

	void deleteByUserId(String userId);
}
