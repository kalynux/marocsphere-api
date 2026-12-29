package ma.marocsphere.modules.community.repositories;

import ma.marocsphere.modules.community.models.Post;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PostRepository extends MongoRepository<Post, String> {
}
