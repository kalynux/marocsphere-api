package ma.marocsphere.modules.orders.repositories;

import java.util.List;

import ma.marocsphere.modules.orders.models.Order;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface OrderRepository extends MongoRepository<Order, String> {

	List<Order> findByCheckoutIdOrderByCreatedAtAscIdAsc(String checkoutId);
}
