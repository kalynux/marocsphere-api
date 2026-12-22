package ma.marocsphere.modules.messaging.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.messaging.dto.MessagingDtos;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.services.ConversationViewer;
import ma.marocsphere.modules.messaging.services.SupportConversationService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The support team's inbox (3.7, inventory #156–#159, D-58): the queue every agent sees, the
 * conversations I took, the ones I closed. Answering one from the queue takes it.
 */
@RestController
@RequestMapping("/api/support/conversations")
@PreAuthorize("hasRole('SUPPORT')")
public class SupportConversationController {

	private final SupportConversationService support;
	private final ConversationViewer viewer;

	public SupportConversationController(SupportConversationService support, ConversationViewer viewer) {
		this.support = support;
		this.viewer = viewer;
	}

	/** {@code view}: {@code QUEUE}, {@code MINE} (default) or {@code CLOSED}. The most recent activity first. */
	@GetMapping
	public ApiResponse<List<MessagingDtos.SupportConversationView>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging,
			@RequestParam(defaultValue = "MINE") SupportConversationService.View view) {
		Page<Conversation> page = support.inbox(jwt.getSubject(), view, paging.pageable(ConversationSorts.RECENT));
		return ApiResponse.page(viewer.supportConversations(page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<MessagingDtos.SupportConversationView> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.supportConversation(support.agentConversation(id)));
	}

	@GetMapping("/{id}/messages")
	public ApiResponse<List<MessagingDtos.MessageView>> messages(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @RequestParam(required = false) String before,
			@RequestParam(required = false) String after, @RequestParam(required = false) Integer limit) {
		return ApiResponse.ok(viewer.messages(support.agentRead(jwt.getSubject(), id, before, after, limit),
				Side.SUPPORT));
	}

	/** Answering a conversation from the queue takes it; another agent's is refused. */
	@PostMapping("/{id}/messages")
	public ResponseEntity<ApiResponse<MessagingDtos.MessageView>> send(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody MessagingDtos.Send body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(viewer.message(
				support.agentSend(jwt.getSubject(), id, body.body()), Side.SUPPORT)));
	}

	@PostMapping("/{id}/close")
	public ApiResponse<MessagingDtos.SupportConversationView> close(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return ApiResponse.ok(viewer.supportConversation(support.close(jwt.getSubject(), id)), "Conversation closed");
	}
}
