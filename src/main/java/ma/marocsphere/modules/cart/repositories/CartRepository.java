package ma.marocsphere.modules.cart.repositories;

import java.util.Optional;

import ma.marocsphere.modules.cart.models.Cart;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CartRepository extends MongoRepository<Cart, String> {

	Optional<Cart> findByClientId(String clientId);

	void deleteByClientId(String clientId);
}
