package ma.marocsphere.modules.community.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.models.PostTagType;
import ma.marocsphere.modules.community.services.InterestGroupService;
import ma.marocsphere.modules.community.services.PostService;
import ma.marocsphere.modules.community.services.PostViewer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The travellers' posts and the interest groups, for everybody (P6.1, D-103). */
@RestController
@RequestMapping("/api/public/community")
public class PublicCommunityController {

	/** The newest first. */
	static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "publishedAt", "_id");

	private final PostService posts;
	private final PostViewer viewer;
	private final InterestGroupService groups;

	public PublicCommunityController(PostService posts, PostViewer viewer, InterestGroupService groups) {
		this.posts = posts;
		this.viewer = viewer;
		this.groups = groups;
	}

	@GetMapping("/posts")
	public ApiResponse<List<CommunityDtos.PostView>> posts(@Valid PageQuery paging,
			@RequestParam(required = false) String groupId, @RequestParam(required = false) PostTagType tagType,
			@RequestParam(required = false) String tagId) {
		Page<Post> page = posts.feed(null, new PostService.Filter(groupId, tagType, tagId, false),
				paging.pageable(NEWEST));
		return ApiResponse.page(viewer.views(null, page.getContent()), PageMeta.from(page));
	}

	/** What a shared link opens. */
	@GetMapping("/posts/{id}")
	public ApiResponse<CommunityDtos.PostView> post(@PathVariable String id) {
		return ApiResponse.ok(viewer.view(null, posts.requireVisible(null, id)));
	}

	@GetMapping("/groups")
	public ApiResponse<List<CommunityDtos.GroupView>> groups() {
		return ApiResponse.ok(groups.open(null, false));
	}

	/** By its id or its slug. */
	@GetMapping("/groups/{id}")
	public ApiResponse<CommunityDtos.GroupView> group(@PathVariable String id) {
		return ApiResponse.ok(groups.view(null, groups.requireOpen(id)));
	}
}
