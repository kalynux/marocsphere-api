package ma.marocsphere.modules.assistant.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.assistant.dto.AssistantDtos;
import ma.marocsphere.modules.assistant.models.AssistantConversation;
import ma.marocsphere.modules.assistant.services.AssistantService;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The client's AI assistant (3.9, inventory #12–16, #31, #104; D-62, D-63). Chat used to be
 * public and kept nothing; it is for clients now, and every exchange is saved.
 */
@RestController
@RequestMapping("/api/client/assistant")
@PreAuthorize("hasRole('CLIENT')")
public class ClientAssistantController {

	private static final Sort RECENT = Sort.by(Sort.Order.desc("lastActivityAt"), Sort.Order.desc("id"));

	private final AssistantService assistant;
	private final ItineraryService itineraries;

	public ClientAssistantController(AssistantService assistant, ItineraryService itineraries) {
		this.assistant = assistant;
		this.itineraries = itineraries;
	}

	/** The most recently active first. */
	@GetMapping("/conversations")
	public ApiResponse<List<AssistantDtos.ConversationView>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging) {
		Page<AssistantConversation> page = assistant.page(jwt.getSubject(), paging.pageable(RECENT));
		return ApiResponse.page(page.getContent().stream().map(AssistantDtos.ConversationView::of).toList(),
				PageMeta.from(page));
	}

	@GetMapping("/conversations/{id}")
	public ApiResponse<AssistantDtos.ConversationView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(AssistantDtos.ConversationView.of(assistant.own(jwt.getSubject(), id)));
	}

	/** An empty conversation. Sending to {@code /chat} without a conversation also starts one. */
	@PostMapping("/conversations")
	public ResponseEntity<ApiResponse<AssistantDtos.ConversationView>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody(required = false) AssistantDtos.CreateRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(AssistantDtos.ConversationView.of(assistant.create(jwt.getSubject(), body))));
	}

	/** Rename. */
	@PatchMapping("/conversations/{id}")
	public ApiResponse<AssistantDtos.ConversationView> rename(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody AssistantDtos.RenameRequest body) {
		return ApiResponse.ok(AssistantDtos.ConversationView.of(assistant.rename(jwt.getSubject(), id, body)));
	}

	/** The conversation and all its messages. */
	@DeleteMapping("/conversations/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		assistant.delete(jwt.getSubject(), id);
		return ApiResponse.message("Conversation deleted");
	}

	/** Oldest first; {@code after} for newer ones, {@code before} to scroll back. */
	@GetMapping("/conversations/{id}/messages")
	public ApiResponse<List<AssistantDtos.MessageView>> messages(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @RequestParam(required = false) String before,
			@RequestParam(required = false) String after, @RequestParam(required = false) Integer limit) {
		AssistantConversation c = assistant.own(jwt.getSubject(), id);
		return ApiResponse.ok(assistant.messages(c, before, after, limit).stream()
			.map(AssistantDtos.MessageView::of)
			.toList());
	}

	/** Asks the assistant; answers once it has replied (it may take a while). */
	@PostMapping("/chat")
	public ApiResponse<AssistantDtos.ChatView> chat(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody AssistantDtos.ChatRequest body) {
		AssistantService.Exchange e = assistant.chat(jwt.getSubject(), body);
		return ApiResponse.ok(new AssistantDtos.ChatView(AssistantDtos.ConversationView.of(e.conversation()),
				AssistantDtos.MessageView.of(e.message()), AssistantDtos.MessageView.of(e.reply())));
	}

	/** Saves a reply's trip draft as an itinerary (marked {@code generatedByAi}). */
	@PostMapping("/messages/{id}/itinerary")
	public ResponseEntity<ApiResponse<ItineraryDtos.ItineraryView>> saveItinerary(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(itineraries.view(assistant.saveItinerary(jwt.getSubject(), id))));
	}
}
