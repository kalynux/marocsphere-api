package ma.marocsphere.modules.orders.repositories;

import ma.marocsphere.modules.orders.models.CheckoutQuote;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CheckoutQuoteRepository extends MongoRepository<CheckoutQuote, String> {
}
