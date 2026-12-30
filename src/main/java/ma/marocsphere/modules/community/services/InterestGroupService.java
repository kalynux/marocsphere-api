package ma.marocsphere.modules.community.services;

import java.time.Clock;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.Photo;
import ma.marocsphere.core.images.Photos;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.GroupMember;
import ma.marocsphere.modules.community.models.InterestGroup;
import ma.marocsphere.modules.community.models.Post;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * The interest groups (P6.1, D-103): staff create and archive them, travellers join and leave. The members and the
 * posts are counted when a group is shown, so no number can drift.
 */
@Service
public class InterestGroupService {

	private static final Sort IN_ORDER = Sort.by("position", "_id");

	private final MongoTemplate mongo;
	private final Photos photos;
	private final Clock clock;

	public InterestGroupService(MongoTemplate mongo, Photos photos, Clock clock) {
		this.mongo = mongo;
		this.photos = photos;
		this.clock = clock;
	}

	// ── Read ─────────────────────────────────────────────────────────────────

	/** {@code viewerId} null: a visitor. {@code joinedOnly}: the groups they are in. */
	public List<CommunityDtos.GroupView> open(String viewerId, boolean joinedOnly) {
		Set<String> joined = joinedBy(viewerId);
		List<InterestGroup> list = mongo.find(Query.query(Criteria.where("archivedAt").is(null)).with(IN_ORDER),
				InterestGroup.class);
		return views(joinedOnly ? list.stream().filter(g -> joined.contains(g.getId())).toList() : list, joined);
	}

	public CommunityDtos.GroupView view(String viewerId, InterestGroup group) {
		return views(List.of(group), joinedBy(viewerId)).getFirst();
	}

	/** By its id or by its slug, the word of its address on the site. */
	public InterestGroup requireOpen(String idOrSlug) {
		return find(idOrSlug).filter(g -> !g.isArchived()).orElseThrow(InterestGroupService::notFound);
	}

	/** The groups to show beside posts or the assistant's replies, by id: the archived ones are left out. */
	public Map<String, CommunityDtos.GroupRef> openRefs(Collection<String> ids) {
		List<String> wanted = ids.stream().filter(Objects::nonNull).distinct().toList();
		if (wanted.isEmpty()) {
			return Map.of();
		}
		return mongo.find(Query.query(Criteria.where("_id").in(wanted).and("archivedAt").is(null)), InterestGroup.class)
			.stream()
			.collect(Collectors.toMap(InterestGroup::getId,
					g -> new CommunityDtos.GroupRef(g.getId(), g.getSlug(), g.getName())));
	}

	/** The open groups this person is in. */
	Set<String> openIdsOf(String userId) {
		return openRefs(joinedBy(userId)).keySet();
	}

	// ── Members ──────────────────────────────────────────────────────────────

	/** Joining again changes nothing. */
	public InterestGroup join(String userId, String id) {
		InterestGroup group = requireOpen(id);
		try {
			mongo.insert(new GroupMember(group.getId(), userId));
		}
		catch (DuplicateKeyException ex) {
			// In it already, which is what was asked.
		}
		return group;
	}

	/** Their posts in it stay. */
	public InterestGroup leave(String userId, String id) {
		InterestGroup group = requireOpen(id);
		mongo.remove(membership(group.getId(), userId), GroupMember.class);
		return group;
	}

	/** The group a post goes in, null for none: an open one its author is in. */
	String requireJoined(String userId, String groupId) {
		if (groupId == null || groupId.isBlank()) {
			return null;
		}
		String id = requireOpen(groupId.trim()).getId();
		if (!mongo.exists(membership(id, userId), GroupMember.class)) {
			throw new AppException(ErrorCode.GROUP_NOT_JOINED);
		}
		return id;
	}

	private Set<String> joinedBy(String userId) {
		return userId == null ? Set.of()
				: mongo.find(Query.query(Criteria.where("userId").is(userId)), GroupMember.class)
					.stream()
					.map(GroupMember::getGroupId)
					.collect(Collectors.toSet());
	}

	private static Query membership(String groupId, String userId) {
		return Query.query(Criteria.where("groupId").is(groupId).and("userId").is(userId));
	}

	// ── Staff ────────────────────────────────────────────────────────────────

	/** Archived ones too, after the others. */
	public List<CommunityDtos.StaffGroup> staffList() {
		List<InterestGroup> list = mongo.find(new Query().with(IN_ORDER), InterestGroup.class);
		return staffViews(list.stream()
			.sorted(Comparator.comparing(InterestGroup::isArchived))
			.toList());
	}

	public CommunityDtos.StaffGroup staffView(InterestGroup group) {
		return staffViews(List.of(group)).getFirst();
	}

	public InterestGroup require(String id) {
		return find(id).orElseThrow(InterestGroupService::notFound);
	}

	public InterestGroup create(CommunityDtos.NewGroup req) {
		try {
			return mongo.insert(new InterestGroup(req.slug(), req.name().texts(), req.description().texts(), req.position()));
		}
		catch (DuplicateKeyException ex) {
			throw new AppException(ErrorCode.GROUP_EXISTS);
		}
	}

	public InterestGroup update(String id, CommunityDtos.GroupChange req) {
		return change(id, new Update().set("name", req.name().texts())
			.set("description", req.description().texts())
			.set("position", req.position()), true);
	}

	public InterestGroup archive(String id) {
		InterestGroup group = require(id);
		return group.isArchived() ? group : change(id, new Update().set("archivedAt", clock.instant()), true);
	}

	public InterestGroup restore(String id) {
		return change(id, new Update().unset("archivedAt"), true);
	}

	public InterestGroup setCover(String id, MultipartFile file) {
		Photo cover = photos.store("groups/" + require(id).getId(), file);
		InterestGroup before;
		try {
			before = change(id, new Update().set("cover", cover), false);
		}
		catch (RuntimeException ex) {
			photos.deleteQuietly(cover);
			throw ex;
		}
		deleteCover(before);
		return require(id);
	}

	public InterestGroup removeCover(String id) {
		deleteCover(change(id, new Update().unset("cover"), false));
		return require(id);
	}

	private void deleteCover(InterestGroup before) {
		if (before.getCover() != null) {
			photos.deleteQuietly(before.getCover());
		}
	}

	/** One atomic update. {@code after} false: the group as it was before it. */
	private InterestGroup change(String id, Update update, boolean after) {
		InterestGroup group = mongo.findAndModify(Query.query(Criteria.where("_id").is(require(id).getId())),
				update.set("updatedAt", clock.instant()), FindAndModifyOptions.options().returnNew(after),
				InterestGroup.class);
		if (group == null) {
			throw notFound();
		}
		return group;
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Optional<InterestGroup> find(String idOrSlug) {
		if (idOrSlug == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(mongo.findOne(
				Query.query(Criteria.where(ObjectId.isValid(idOrSlug) ? "_id" : "slug").is(idOrSlug)),
				InterestGroup.class));
	}

	private List<CommunityDtos.GroupView> views(List<InterestGroup> list, Set<String> joined) {
		Map<String, Long> members = members(list);
		Map<String, Long> posts = posts(list);
		return list.stream()
			.map(g -> new CommunityDtos.GroupView(g.getId(), g.getSlug(), g.getName(), g.getDescription(),
					g.getCover() == null ? null : photos.view(g.getCover()), members.getOrDefault(g.getId(), 0L),
					posts.getOrDefault(g.getId(), 0L), joined.contains(g.getId())))
			.toList();
	}

	private List<CommunityDtos.StaffGroup> staffViews(List<InterestGroup> list) {
		Map<String, Long> members = members(list);
		Map<String, Long> posts = posts(list);
		return list.stream()
			.map(g -> new CommunityDtos.StaffGroup(g.getId(), g.getSlug(), g.getName(), g.getDescription(),
					g.getCover() == null ? null : photos.view(g.getCover()), g.getPosition(),
					members.getOrDefault(g.getId(), 0L), posts.getOrDefault(g.getId(), 0L), g.getArchivedAt(),
					g.getCreatedAt(), g.getUpdatedAt()))
			.toList();
	}

	private Map<String, Long> members(List<InterestGroup> list) {
		return counts(GroupMember.class, new Criteria(), list);
	}

	private Map<String, Long> posts(List<InterestGroup> list) {
		return counts(Post.class, PostService.publicCriteria(), list);
	}

	private Map<String, Long> counts(Class<?> type, Criteria criteria, List<InterestGroup> list) {
		Map<String, Long> counts = new HashMap<>();
		mongo.aggregate(Aggregation.newAggregation(type,
				Aggregation.match(criteria.and("groupId").in(list.stream().map(InterestGroup::getId).toList())),
				Aggregation.group("groupId").count().as("n")), type, Document.class)
			.forEach(d -> counts.put(d.get("_id").toString(), ((Number) d.get("n")).longValue()));
		return counts;
	}

	private static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Group not found");
	}
}
