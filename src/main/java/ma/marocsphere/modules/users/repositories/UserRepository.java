package ma.marocsphere.modules.users.repositories;

import java.util.Optional;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserRepository extends MongoRepository<User, String> {

	/** {@code email} must already be normalised ({@link User#normaliseEmail}). */
	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByRole(Role role);
}
