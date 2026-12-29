package ma.marocsphere.modules.community.services;

import java.util.List;
import java.util.Map;
import java.util.Set;

import ma.marocsphere.core.images.ImageGallery;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Builds the views of the posts; a list costs one lookup of each kind. */
@Component
public class PostViewer {

	private final PostService posts;
	private final PostTags tags;
	private final InterestGroupService groups;
	private final UserService users;
	private final ImageGallery gallery;

	public PostViewer(PostService posts, PostTags tags, InterestGroupService groups, UserService users,
			ImageGallery gallery) {
		this.posts = posts;
		this.tags = tags;
		this.groups = groups;
		this.users = users;
		this.gallery = gallery;
	}

	/** {@code viewerId} null: a visitor. */
	public List<CommunityDtos.PostView> views(String viewerId, List<Post> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Post::getAuthorUserId).toList());
		Map<String, CommunityDtos.GroupRef> refs = refs(list);
		Map<String, List<CommunityDtos.TagView>> tagged = tags.viewsOf(list);
		Set<String> liked = posts.likedBy(viewerId, list.stream().map(Post::getId).toList());
		return list.stream()
			.map(p -> new CommunityDtos.PostView(p.getId(), p.getText(), gallery.views(p.getImages()),
					new CommunityDtos.Author(ReviewViewer.shortName(people.get(p.getAuthorUserId()))), group(refs, p),
					tagged.get(p.getId()), p.getLikeCount(), liked.contains(p.getId()),
					p.getAuthorUserId().equals(viewerId), p.getPublishedAt()))
			.toList();
	}

	public CommunityDtos.PostView view(String viewerId, Post post) {
		return views(viewerId, List.of(post)).getFirst();
	}

	public List<CommunityDtos.OwnPost> owns(List<Post> list) {
		Map<String, CommunityDtos.GroupRef> refs = refs(list);
		Map<String, List<CommunityDtos.TagView>> tagged = tags.viewsOf(list);
		return list.stream()
			.map(p -> new CommunityDtos.OwnPost(p.getId(), p.getStatus(), p.getText(), gallery.views(p.getImages()),
					group(refs, p), tagged.get(p.getId()), p.getLikeCount(),
					p.isHidden() ? new CommunityDtos.Hidden(p.getHiddenAt(), p.getHiddenReason(), p.isHiddenAutomatically())
							: null,
					p.getCreatedAt(), p.getPublishedAt()))
			.toList();
	}

	public CommunityDtos.OwnPost own(Post post) {
		return owns(List.of(post)).getFirst();
	}

	public List<CommunityDtos.StaffPost> staff(List<Post> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Post::getAuthorUserId).toList());
		Map<String, CommunityDtos.GroupRef> refs = refs(list);
		Map<String, List<CommunityDtos.TagView>> tagged = tags.viewsOf(list);
		return list.stream().map(p -> {
			User u = people.get(p.getAuthorUserId());
			return new CommunityDtos.StaffPost(p.getId(), p.getText(), gallery.views(p.getImages()),
					new CommunityDtos.StaffAuthor(p.getAuthorUserId(), u == null ? null : users.profileId(u).orElse(null),
							ReviewViewer.fullName(u), u == null ? null : u.getEmail(), u != null && u.isEnabled()),
					group(refs, p), tagged.get(p.getId()), p.getLikeCount(), p.isPublic(), p.getHiddenAt(),
					p.getHiddenReason(), p.getHiddenBy(), p.isHiddenAutomatically(), p.getCheckedAt(), p.getPublishedAt());
		}).toList();
	}

	public CommunityDtos.StaffPost staff(Post post) {
		return staff(List.of(post)).getFirst();
	}

	private Map<String, CommunityDtos.GroupRef> refs(List<Post> list) {
		return groups.openRefs(list.stream().map(Post::getGroupId).toList());
	}

	private static CommunityDtos.GroupRef group(Map<String, CommunityDtos.GroupRef> refs, Post p) {
		return p.getGroupId() == null ? null : refs.get(p.getGroupId());
	}
}
