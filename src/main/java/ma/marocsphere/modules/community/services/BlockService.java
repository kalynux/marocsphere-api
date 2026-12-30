package ma.marocsphere.modules.community.services;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.models.UserBlock;
import ma.marocsphere.modules.community.repositories.PostRepository;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * The people someone no longer wants to read (P6.1, D-103). They are blocked from one of their posts, so the apps
 * never need another person's account id.
 */
@Service
public class BlockService {

	public static final int MAX_BLOCKS = 500;

	private final MongoTemplate mongo;
	private final PostRepository posts;
	private final UserService users;

	public BlockService(MongoTemplate mongo, PostRepository posts, UserService users) {
		this.mongo = mongo;
		this.posts = posts;
		this.users = users;
	}

	/** Blocking again changes nothing. */
	public CommunityDtos.BlockView block(String userId, String postId) {
		Post post = postId == null || !ObjectId.isValid(postId.trim()) ? null : posts.findById(postId.trim()).orElse(null);
		if (post == null || !post.isPublished()) {
			throw new AppException(ErrorCode.NOT_FOUND, "Post not found");
		}
		String other = post.getAuthorUserId();
		if (other.equals(userId)) {
			throw new AppException(ErrorCode.BLOCK_NOT_ALLOWED);
		}
		Query pair = Query.query(Criteria.where("blockerUserId").is(userId).and("blockedUserId").is(other));
		UserBlock block = mongo.findOne(pair, UserBlock.class);
		if (block == null) {
			if (mongo.count(of(userId), UserBlock.class) >= MAX_BLOCKS) {
				throw new AppException(ErrorCode.BLOCK_LIMIT_REACHED);
			}
			try {
				block = mongo.insert(new UserBlock(userId, other));
			}
			catch (DuplicateKeyException ex) {
				block = mongo.findOne(pair, UserBlock.class);
			}
		}
		return views(List.of(block)).getFirst();
	}

	/** The last one blocked first. */
	public List<CommunityDtos.BlockView> list(String userId) {
		return views(mongo.find(of(userId).with(Sort.by(Sort.Direction.DESC, "createdAt", "_id")), UserBlock.class));
	}

	public void unblock(String userId, String id) {
		if (!ObjectId.isValid(id) || mongo.remove(
				Query.query(Criteria.where("_id").is(id).and("blockerUserId").is(userId)), UserBlock.class)
			.getDeletedCount() == 0) {
			throw new AppException(ErrorCode.NOT_FOUND, "Block not found");
		}
	}

	/** {@code userId} null: a visitor, who blocks nobody. */
	Set<String> blockedBy(String userId) {
		return userId == null ? Set.of()
				: mongo.find(of(userId), UserBlock.class).stream().map(UserBlock::getBlockedUserId).collect(Collectors.toSet());
	}

	private static Query of(String userId) {
		return Query.query(Criteria.where("blockerUserId").is(userId));
	}

	private List<CommunityDtos.BlockView> views(List<UserBlock> list) {
		Map<String, User> people = users.findByIds(list.stream().map(UserBlock::getBlockedUserId).toList());
		return list.stream()
			.map(b -> new CommunityDtos.BlockView(b.getId(), ReviewViewer.shortName(people.get(b.getBlockedUserId())),
					b.getCreatedAt()))
			.toList();
	}
}
