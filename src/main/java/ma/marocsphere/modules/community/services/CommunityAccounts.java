package ma.marocsphere.modules.community.services;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.community.models.GroupMember;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.models.PostLike;
import ma.marocsphere.modules.community.models.UserBlock;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * What an account's end does to the community, in the account's own transaction: a suspended person's posts leave the
 * site and come back with them; a closed one's posts, likes, groups and blocks are deleted (D-38).
 */
@Component
public class CommunityAccounts {

	private final MongoTemplate mongo;
	private final ImageGallery gallery;
	private final UserService users;

	public CommunityAccounts(MongoTemplate mongo, ImageGallery gallery, UserService users) {
		this.mongo = mongo;
		this.gallery = gallery;
		this.users = users;
	}

	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.role() != Role.CLIENT) {
			return;
		}
		String userId = event.userId();
		if (event.enabled() || users.findById(userId).map(User::getStatus).orElse(null) != UserStatus.CLOSED) {
			mongo.updateMulti(where("authorUserId", userId), Update.update("authorEnabled", event.enabled()), Post.class);
			return;
		}
		List<Post> posts = mongo.findAllAndRemove(where("authorUserId", userId), Post.class);
		mongo.remove(Query.query(Criteria.where("postId").in(posts.stream().map(Post::getId).toList())), PostLike.class);
		List<String> liked = mongo.findAllAndRemove(where("userId", userId), PostLike.class)
			.stream()
			.map(PostLike::getPostId)
			.toList();
		mongo.updateMulti(Query.query(Criteria.where("_id").in(liked)), new Update().inc("likeCount", -1), Post.class);
		mongo.remove(where("userId", userId), GroupMember.class);
		mongo.remove(where("blockerUserId", userId), UserBlock.class);
		mongo.remove(where("blockedUserId", userId), UserBlock.class);
		deleteOnceClosed(posts.stream().flatMap(p -> p.getImages().stream()).toList());
	}

	/** The photos only once the closing is saved: it could still be undone. */
	private void deleteOnceClosed(List<GalleryImage> images) {
		if (images.isEmpty()) {
			return;
		}
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			gallery.deleteFiles(images);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				gallery.deleteFiles(images);
			}
		});
	}

	private static Query where(String field, String userId) {
		return Query.query(Criteria.where(field).is(userId));
	}
}
