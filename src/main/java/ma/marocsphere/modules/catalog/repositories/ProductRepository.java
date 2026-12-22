package ma.marocsphere.modules.catalog.repositories;

import ma.marocsphere.modules.catalog.models.Product;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProductRepository extends MongoRepository<Product, String> {
}
