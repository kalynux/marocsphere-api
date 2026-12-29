package ma.marocsphere.modules.community.services;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.config.CommunityProperties;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.events.CommunityEvents;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.models.PostLike;
import ma.marocsphere.modules.community.models.PostTagType;
import ma.marocsphere.modules.community.repositories.PostRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * The travellers' posts (P6.1, D-103): drafts, publishing, the feeds, likes, and what staff or the reports hide.
 * Only a draft is saved whole; a published post moves by atomic updates, so two likes at once both count.
 */
@Service
public class PostService {

	private final PostRepository posts;
	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final ImageGallery gallery;
	private final PostTags tags;
	private final InterestGroupService groups;
	private final BlockService blocks;
	private final UserService users;
	private final CommunityProperties settings;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public PostService(PostRepository posts, MongoTemplate mongo, Transactions transactions, ImageGallery gallery,
			PostTags tags, InterestGroupService groups, BlockService blocks, UserService users,
			CommunityProperties settings, ApplicationEventPublisher events, Clock clock) {
		this.posts = posts;
		this.mongo = mongo;
		this.transactions = transactions;
		this.gallery = gallery;
		this.tags = tags;
		this.groups = groups;
		this.blocks = blocks;
		this.users = users;
		this.settings = settings;
		this.events = events;
		this.clock = clock;
	}

	/** Everybody sees it. {@code Post.isPublic()} is the same rule for a loaded post: change both. */
	public static Criteria publicCriteria() {
		return Criteria.where("status").is(PublicationStatus.PUBLISHED).and("authorEnabled").is(true)
			.and("hiddenAt").is(null);
	}

	// ── Write ────────────────────────────────────────────────────────────────

	public Post create(String userId, CommunityDtos.PostRequest req) {
		Post post = new Post(userId);
		apply(post, req);
		return posts.save(post);
	}

	/** A draft only: what is published stays as people liked it. */
	public Post update(String userId, String id, CommunityDtos.PostRequest req) {
		Post post = requireOwnDraft(userId, id);
		apply(post, req);
		return save(post);
	}

	private void apply(Post post, CommunityDtos.PostRequest req) {
		post.setText(req.text() == null || req.text().isBlank() ? null : req.text().trim());
		post.setGroupId(groups.requireJoined(post.getAuthorUserId(), req.groupId()));
		post.setTags(tags.of(post.getAuthorUserId(), req.tags()));
	}

	/** On the site at once, for good. */
	public Post publish(String userId, String id) {
		Post draft = requireOwnDraft(userId, id);
		if (draft.getText() == null && draft.getImages().isEmpty()) {
			throw new AppException(ErrorCode.POST_EMPTY);
		}
		// They may have left the group, or staff archived it, since the draft was written.
		groups.requireJoined(userId, draft.getGroupId());
		Instant now = clock.instant();
		Post published = mongo.findAndModify(
				Query.query(Criteria.where("_id").is(id).and("status").is(PublicationStatus.DRAFT)
					.and("version").is(draft.getVersion())),
				new Update().set("status", PublicationStatus.PUBLISHED).set("publishedAt", now).set("updatedAt", now)
					.inc("version", 1),
				FindAndModifyOptions.options().returnNew(true), Post.class);
		if (published == null) {
			throw changedMeanwhile();
		}
		return published;
	}

	/** Its likes and photos go with it. A report case keeps the text it copied. */
	public void delete(String userId, String id) {
		requireOwn(userId, id);
		Post deleted = transactions.writeAgainOnConflict(() -> {
			mongo.remove(Query.query(Criteria.where("postId").is(id)), PostLike.class);
			return mongo.findAndRemove(byId(id), Post.class);
		});
		if (deleted != null) {
			gallery.deleteFiles(deleted.getImages());
		}
	}

	// ── The photos of a draft ────────────────────────────────────────────────

	public GalleryImage addImage(String userId, String id, MultipartFile file) {
		return gallery.add(() -> requireOwnDraft(userId, id), p -> "posts/" + p.getId(), file, false,
				ErrorCode.POST_IMAGE_LIMIT_REACHED, this::save);
	}

	public void deleteImage(String userId, String id, String imageId) {
		gallery.delete(requireOwnDraft(userId, id), imageId, this::save);
	}

	public List<GalleryImage> reorderImages(String userId, String id, List<String> imageIds) {
		return gallery.reorder(requireOwnDraft(userId, id), imageIds, this::save);
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	/** Every field may be null. {@code tagType} and {@code tagId} go together. */
	public record Filter(String groupId, PostTagType tagType, String tagId, boolean myGroups) {
	}

	/** {@code viewerId} null: a visitor. A signed-in traveller does not see the people they blocked. */
	public Page<Post> feed(String viewerId, Filter f, Pageable pageable) {
		Criteria c = publicCriteria();
		if (f.groupId() != null) {
			c = c.and("groupId").is(groups.requireOpen(f.groupId()).getId());
		}
		else if (f.myGroups()) {
			c = c.and("groupId").in(groups.openIdsOf(viewerId));
		}
		if ((f.tagType() == null) != (f.tagId() == null)) {
			throw UserService.invalidField(f.tagType() == null ? "tagType" : "tagId", "tagType and tagId go together");
		}
		if (f.tagType() == PostTagType.ITINERARY) {
			throw UserService.invalidField("tagType", "Posts are not listed by trip");
		}
		if (f.tagType() != null) {
			c = c.and("tags").elemMatch(
					Criteria.where("type").is(f.tagType()).and("itemId").is(UserService.validId(f.tagId(), "tagId")));
		}
		Set<String> blocked = blocks.blockedBy(viewerId);
		if (!blocked.isEmpty()) {
			c = c.and("authorUserId").nin(blocked);
		}
		return page(c, pageable);
	}

	/** One post as {@code viewerId} (null: a visitor) may see it. */
	public Post requireVisible(String viewerId, String id) {
		return find(id).filter(Post::isPublic)
			.filter(p -> !blocks.blockedBy(viewerId).contains(p.getAuthorUserId()))
			.orElseThrow(PostService::notFound);
	}

	/** Their own posts, drafts and hidden ones included. */
	public Page<Post> ownPage(String userId, PublicationStatus status, Pageable pageable) {
		Criteria c = Criteria.where("authorUserId").is(userId);
		return page(status == null ? c : c.and("status").is(status), pageable);
	}

	public Post requireOwn(String userId, String id) {
		return find(id).filter(p -> p.getAuthorUserId().equals(userId)).orElseThrow(PostService::notFound);
	}

	public Optional<Post> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : posts.findById(id);
	}

	// ── Likes ────────────────────────────────────────────────────────────────

	/** Liking again changes nothing. */
	public Post like(String userId, String id) {
		Post post = requireVisible(userId, id);
		if (mongo.exists(likeOf(userId, id), PostLike.class)) {
			return post;
		}
		try {
			return transactions.writeAgainOnConflict(() -> {
				Post liked = mongo.findAndModify(Query.query(publicCriteria().and("_id").is(id)),
						new Update().inc("likeCount", 1), FindAndModifyOptions.options().returnNew(true), Post.class);
				if (liked == null) {
					throw notFound();
				}
				mongo.insert(new PostLike(id, userId));
				return liked;
			});
		}
		catch (DuplicateKeyException ex) {
			// Liked twice at once: the other request counted it, and this transaction was undone.
			return requireVisible(userId, id);
		}
	}

	/** Not liked: nothing changes. */
	public Post unlike(String userId, String id) {
		requireVisible(userId, id);
		transactions.writeAgainOnConflict(() -> {
			if (mongo.remove(likeOf(userId, id), PostLike.class).getDeletedCount() > 0) {
				mongo.updateFirst(byId(id), new Update().inc("likeCount", -1), Post.class);
			}
			return null;
		});
		return requireVisible(userId, id);
	}

	/** Which of these posts this person likes. */
	public Set<String> likedBy(String userId, Collection<String> postIds) {
		if (userId == null || postIds.isEmpty()) {
			return Set.of();
		}
		return mongo.find(Query.query(Criteria.where("userId").is(userId).and("postId").in(postIds)), PostLike.class)
			.stream()
			.map(PostLike::getPostId)
			.collect(Collectors.toSet());
	}

	private static Query likeOf(String userId, String postId) {
		return Query.query(Criteria.where("postId").is(postId).and("userId").is(userId));
	}

	// ── Staff and reports ────────────────────────────────────────────────────

	/** Every field may be null. */
	public record StaffFilter(String q, Boolean hidden, String groupId, String authorUserId) {
	}

	/** Every published post, also those nobody sees. Drafts are their author's only. */
	public Page<Post> staffPage(StaffFilter f, Pageable pageable) {
		Criteria c = Criteria.where("status").is(PublicationStatus.PUBLISHED);
		if (f.hidden() != null) {
			c = f.hidden() ? c.and("hiddenAt").ne(null) : c.and("hiddenAt").is(null);
		}
		if (f.groupId() != null) {
			c = c.and("groupId").is(UserService.validId(f.groupId(), "groupId"));
		}
		if (f.authorUserId() != null) {
			c = c.and("authorUserId").is(UserService.validId(f.authorUserId(), "authorUserId"));
		}
		if (f.q() != null && !f.q().isBlank()) {
			c = c.and("text").regex(
					Pattern.compile(Pattern.quote(f.q().trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
		}
		return page(c, pageable);
	}

	public Post requirePublished(String id) {
		return find(id).filter(Post::isPublished).orElseThrow(PostService::notFound);
	}

	/** Off the site at once, until {@link #unhide}. Again with another reason replaces the reason. */
	public Post hide(String staffUserId, String id, String reason) {
		String why = reason.trim();
		return transactions.writeAgainOnConflict(() -> {
			Post post = requirePublished(id);
			if (post.isHidden() && why.equals(post.getHiddenReason())) {
				return post;
			}
			Update update = new Update().set("hiddenReason", why).set("hiddenBy", new ObjectId(staffUserId))
				.set("hiddenAutomatically", false);
			if (!post.isHidden()) {
				update.set("hiddenAt", clock.instant());
			}
			return moderate(byId(id), update);
		});
	}

	/** Back on the site; the number of reports no longer hides it. */
	public Post unhide(String id) {
		return transactions.writeAgainOnConflict(() -> {
			Post post = requirePublished(id);
			return post.isHidden() ? moderate(byId(id), shownAgain()) : post;
		});
	}

	/** Staff found nothing wrong in its reports: it comes back if these had hidden it. */
	public void reportsDismissed(String id) {
		transactions.writeAgainOnConflict(() -> {
			Post post = find(id).orElse(null);
			if (post == null) {
				return null;
			}
			if (post.isHiddenAutomatically()) {
				return moderate(byId(id), shownAgain());
			}
			mongo.updateFirst(byId(id), new Update().set("checkedAt", clock.instant()), Post.class);
			return null;
		});
	}

	/**
	 * Hides it once enough people reported it, until staff look at it. Only people who confirmed their address count,
	 * or a few accounts made in a minute could take anyone's post off the site.
	 */
	public void reported(String id, Collection<String> reporterUserIds) {
		if (reporterUserIds.size() < settings.autoHideReports()) {
			return;
		}
		long confirmed = users.findByIds(reporterUserIds).values().stream().filter(u -> u.getEmailVerifiedAt() != null).count();
		if (confirmed < settings.autoHideReports()) {
			return;
		}
		transactions.writeAgainOnConflict(() -> moderate(
				Query.query(publicCriteria().and("_id").is(id).and("checkedAt").is(null)),
				new Update().set("hiddenAt", clock.instant()).set("hiddenAutomatically", true)));
	}

	private Update shownAgain() {
		return new Update().unset("hiddenAt").unset("hiddenReason").unset("hiddenBy").set("hiddenAutomatically", false)
			.set("checkedAt", clock.instant());
	}

	/** Null when the post is no longer as {@code query} wants it. In a transaction. */
	private Post moderate(Query query, Update update) {
		Post saved = mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true), Post.class);
		if (saved != null) {
			events.publishEvent(new CommunityEvents.PostModerated(saved));
		}
		return saved;
	}

	// ── Forgotten drafts ─────────────────────────────────────────────────────

	/** Drafts nobody touched since {@code before}. */
	public List<Post> draftsUntouchedSince(Instant before) {
		return mongo.find(Query.query(forgotten(before)), Post.class);
	}

	/** Unless its author came back to it in the meantime. */
	public void deleteDraft(Post draft, Instant before) {
		if (mongo.remove(Query.query(forgotten(before).and("_id").is(draft.getId())), Post.class).getDeletedCount() > 0) {
			gallery.deleteFiles(draft.getImages());
		}
	}

	private static Criteria forgotten(Instant before) {
		return Criteria.where("status").is(PublicationStatus.DRAFT).and("updatedAt").lt(before);
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Post requireOwnDraft(String userId, String id) {
		Post post = requireOwn(userId, id);
		if (post.isPublished()) {
			throw new AppException(ErrorCode.POST_ALREADY_PUBLISHED);
		}
		return post;
	}

	private Post save(Post draft) {
		try {
			return posts.save(draft);
		}
		catch (OptimisticLockingFailureException ex) {
			throw changedMeanwhile();
		}
	}

	private Page<Post> page(Criteria criteria, Pageable pageable) {
		List<Post> content = mongo.find(Query.query(criteria).with(pageable), Post.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(Query.query(criteria), Post.class));
	}

	private static Query byId(String id) {
		return Query.query(Criteria.where("_id").is(id));
	}

	private static AppException changedMeanwhile() {
		return new AppException(ErrorCode.CONFLICT, "The post changed meanwhile: reload it and try again");
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Post not found");
	}
}
