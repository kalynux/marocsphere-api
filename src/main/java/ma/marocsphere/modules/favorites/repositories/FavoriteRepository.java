package ma.marocsphere.modules.favorites.repositories;

import java.util.List;
import java.util.Optional;

import ma.marocsphere.modules.favorites.models.Favorite;
import ma.marocsphere.modules.favorites.models.FavoriteType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FavoriteRepository extends MongoRepository<Favorite, String> {

	Optional<Favorite> findByClientIdAndItemTypeAndItemId(String clientId, FavoriteType itemType, String itemId);

	Page<Favorite> findByClientId(String clientId, Pageable pageable);

	Page<Favorite> findByClientIdAndItemType(String clientId, FavoriteType itemType, Pageable pageable);

	List<Favorite> findByClientIdAndItemType(String clientId, FavoriteType itemType);

	List<Favorite> findByClientId(String clientId);

	long countByClientId(String clientId);

	long deleteByClientIdAndItemTypeAndItemId(String clientId, FavoriteType itemType, String itemId);

	long deleteByClientId(String clientId);
}
