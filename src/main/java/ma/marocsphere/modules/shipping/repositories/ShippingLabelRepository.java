package ma.marocsphere.modules.shipping.repositories;

import ma.marocsphere.modules.shipping.models.ShippingLabel;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShippingLabelRepository extends MongoRepository<ShippingLabel, String> {
}
