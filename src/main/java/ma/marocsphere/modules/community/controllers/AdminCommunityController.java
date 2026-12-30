package ma.marocsphere.modules.community.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.services.InterestGroupService;
import ma.marocsphere.modules.community.services.PostService;
import ma.marocsphere.modules.community.services.PostViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Staff look after the community (P6.1, D-103): they hide a post with a reason, show it again, and keep the interest
 * groups. These routes also answer when the community is turned off.
 */
@RestController
@RequestMapping("/api/admin/community")
@StaffOnly
public class AdminCommunityController {

	private final PostService posts;
	private final PostViewer viewer;
	private final InterestGroupService groups;
	private final StaffAccess staff;

	public AdminCommunityController(PostService posts, PostViewer viewer, InterestGroupService groups,
			StaffAccess staff) {
		this.posts = posts;
		this.viewer = viewer;
		this.groups = groups;
		this.staff = staff;
	}

	// ── Posts ────────────────────────────────────────────────────────────────

	/** Newest first, without drafts. {@code hidden}: both when absent. {@code q} is looked for in the text. */
	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/posts")
	public ApiResponse<List<CommunityDtos.StaffPost>> posts(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) Boolean hidden,
			@RequestParam(required = false) String groupId, @RequestParam(required = false) String authorUserId) {
		Page<Post> page = posts.staffPage(new PostService.StaffFilter(q, hidden, groupId, authorUserId),
				paging.pageable(PublicCommunityController.NEWEST));
		return ApiResponse.page(viewer.staff(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/posts/{id}")
	public ApiResponse<CommunityDtos.StaffPost> post(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(posts.requirePublished(id)));
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/posts/{id}/hide")
	public ApiResponse<CommunityDtos.StaffPost> hide(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody CommunityDtos.HidePostRequest body) {
		Post post = posts.hide(jwt.getSubject(), id, body.reason());
		staff.note("post", Map.of("authorUserId", post.getAuthorUserId(), "reason", post.getHiddenReason()));
		return ApiResponse.ok(viewer.staff(post), "Post hidden");
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/posts/{id}/unhide")
	public ApiResponse<CommunityDtos.StaffPost> unhide(@PathVariable String id) {
		Post post = posts.unhide(id);
		staff.note("post", Map.of("authorUserId", post.getAuthorUserId()));
		return ApiResponse.ok(viewer.staff(post), "Post shown again");
	}

	// ── Interest groups ──────────────────────────────────────────────────────

	/** In the order of the site, the archived ones last. */
	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/groups")
	public ApiResponse<List<CommunityDtos.StaffGroup>> groups() {
		return ApiResponse.ok(groups.staffList());
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/groups/{id}")
	public ApiResponse<CommunityDtos.StaffGroup> group(@PathVariable String id) {
		return ApiResponse.ok(groups.staffView(groups.require(id)));
	}

	@RequiresPermission(Permission.COMMUNITY_GROUPS_EDIT)
	@PostMapping("/groups")
	public ResponseEntity<ApiResponse<CommunityDtos.StaffGroup>> create(
			@Valid @RequestBody CommunityDtos.NewGroup body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(groups.staffView(groups.create(body))));
	}

	@RequiresPermission(Permission.COMMUNITY_GROUPS_EDIT)
	@PutMapping("/groups/{id}")
	public ApiResponse<CommunityDtos.StaffGroup> update(@PathVariable String id,
			@Valid @RequestBody CommunityDtos.GroupChange body) {
		return ApiResponse.ok(groups.staffView(groups.update(id, body)));
	}

	/** Off the site; its members and its posts are kept. */
	@RequiresPermission(Permission.COMMUNITY_GROUPS_EDIT)
	@PostMapping("/groups/{id}/archive")
	public ApiResponse<CommunityDtos.StaffGroup> archive(@PathVariable String id) {
		return ApiResponse.ok(groups.staffView(groups.archive(id)), "Group archived");
	}

	@RequiresPermission(Permission.COMMUNITY_GROUPS_EDIT)
	@PostMapping("/groups/{id}/restore")
	public ApiResponse<CommunityDtos.StaffGroup> restore(@PathVariable String id) {
		return ApiResponse.ok(groups.staffView(groups.restore(id)), "Group restored");
	}

	@RequiresPermission(Permission.COMMUNITY_GROUPS_EDIT)
	@PutMapping(path = "/groups/{id}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<CommunityDtos.StaffGroup> cover(@PathVariable String id, @RequestPart("file") MultipartFile file) {
		return ApiResponse.ok(groups.staffView(groups.setCover(id, file)));
	}

	@RequiresPermission(Permission.COMMUNITY_GROUPS_EDIT)
	@DeleteMapping("/groups/{id}/cover")
	public ApiResponse<CommunityDtos.StaffGroup> removeCover(@PathVariable String id) {
		return ApiResponse.ok(groups.staffView(groups.removeCover(id)));
	}
}
