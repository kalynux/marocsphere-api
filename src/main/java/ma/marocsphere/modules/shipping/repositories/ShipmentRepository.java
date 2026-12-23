package ma.marocsphere.modules.shipping.repositories;

import java.util.Optional;

import ma.marocsphere.modules.shipping.models.Shipment;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShipmentRepository extends MongoRepository<Shipment, String> {

	Optional<Shipment> findByOrderId(String orderId);
}
