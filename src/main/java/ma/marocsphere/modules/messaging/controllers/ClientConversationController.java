package ma.marocsphere.modules.messaging.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.messaging.dto.MessagingDtos;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.services.ConversationViewer;
import ma.marocsphere.modules.messaging.services.DirectConversationService;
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

/** The client's conversations with artisans and guides (3.7, inventory #41–#44, D-58). */
@RestController
@RequestMapping("/api/client/conversations")
@PreAuthorize("hasRole('CLIENT')")
public class ClientConversationController {

	private final DirectConversationService conversations;
	private final ConversationViewer viewer;

	public ClientConversationController(DirectConversationService conversations, ConversationViewer viewer) {
		this.conversations = conversations;
		this.viewer = viewer;
	}

	/** The most recent activity first. */
	@GetMapping
	public ApiResponse<List<MessagingDtos.ConversationView>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging) {
		Page<Conversation> page = conversations.clientPage(jwt.getSubject(), paging.pageable(ConversationSorts.RECENT));
		return ApiResponse.page(viewer.conversations(page.getContent(), Side.CLIENT), PageMeta.from(page));
	}

	/** Finds or starts the conversation with an artisan or guide: 201 when started, 200 when found. */
	@PostMapping
	public ResponseEntity<ApiResponse<MessagingDtos.ConversationView>> open(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody MessagingDtos.OpenWithProvider body) {
		DirectConversationService.Opened opened = conversations.clientOpen(jwt.getSubject(), body.providerType(),
				body.providerId());
		return ResponseEntity.status(opened.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(ApiResponse.ok(viewer.conversation(opened.conversation(), Side.CLIENT)));
	}

	@GetMapping("/{id}")
	public ApiResponse<MessagingDtos.ConversationView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.conversation(conversations.clientConversation(jwt.getSubject(), id), Side.CLIENT));
	}

	/** Oldest first; {@code after} to poll, {@code before} to scroll back. Marks the conversation read. */
	@GetMapping("/{id}/messages")
	public ApiResponse<List<MessagingDtos.MessageView>> messages(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @RequestParam(required = false) String before,
			@RequestParam(required = false) String after, @RequestParam(required = false) Integer limit) {
		Conversation c = conversations.clientConversation(jwt.getSubject(), id);
		return ApiResponse.ok(viewer.messages(conversations.read(c, Side.CLIENT, before, after, limit), Side.CLIENT));
	}

	@PostMapping("/{id}/messages")
	public ResponseEntity<ApiResponse<MessagingDtos.MessageView>> send(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody MessagingDtos.Send body) {
		Conversation c = conversations.clientConversation(jwt.getSubject(), id);
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(viewer.message(
				conversations.send(c, Side.CLIENT, Role.CLIENT, jwt.getSubject(), body.body()), Side.CLIENT)));
	}
}
