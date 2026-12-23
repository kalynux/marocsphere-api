package ma.marocsphere.modules.clients.controllers;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.clients.dto.AdminClientRequests;
import ma.marocsphere.modules.clients.dto.ClientResponse;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.users.dto.SuspendRequest;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/admin/clients} (inventory #33, #34, #39, #40). Each route's permission: docs/ADMIN-PERMISSIONS.md. */
@RestController
@RequestMapping("/api/admin/clients")
@StaffOnly
public class AdminClientController {

	private final ClientService clients;
	private final UserService users;

	public AdminClientController(ClientService clients, UserService users) {
		this.clients = clients;
		this.users = users;
	}

	/** {@code ?status=SUSPENDED&q=sara&page=1&limit=20}. Newest first; CLOSED only when asked for. */
	@RequiresPermission(Permission.ACCOUNTS_VIEW)
	@GetMapping
	public ApiResponse<List<ClientResponse>> list(@Valid PageQuery paging, @RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) String q) {
		Page<ClientResponse> page = clients.adminPage(status, q, paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.getContent().stream().filter(Objects::nonNull).toList(), PageMeta.from(page));
	}

	/** One account, for a page that is opened by its address or reloaded. Closed ones too. */
	@RequiresPermission(Permission.ACCOUNTS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<ClientResponse> get(@PathVariable String id) {
		return ApiResponse.ok(clients.view(clients.require(id)));
	}

	@RequiresPermission(Permission.ACCOUNTS_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<ClientResponse>> create(@Valid @RequestBody AdminClientRequests.Create body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(clients.adminCreate(body.account())));
	}

	@RequiresPermission(Permission.ACCOUNTS_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<ClientResponse> update(@PathVariable String id, @Valid @RequestBody AdminClientRequests.Update body) {
		return ApiResponse.ok(clients.adminUpdate(id, body.account()));
	}

	@RequiresPermission(Permission.ACCOUNTS_SUSPEND)
	@PostMapping("/{id}/suspend")
	public ApiResponse<ClientResponse> suspend(@PathVariable String id, @Valid @RequestBody(required = false) SuspendRequest body) {
		Client client = clients.require(id);
		return ApiResponse.ok(ClientResponse.of(client, users.suspend(client.getUserId(), body == null ? null : body.reason())));
	}

	@RequiresPermission(Permission.ACCOUNTS_SUSPEND)
	@PostMapping("/{id}/reactivate")
	public ApiResponse<ClientResponse> reactivate(@PathVariable String id) {
		Client client = clients.require(id);
		return ApiResponse.ok(ClientResponse.of(client, users.reactivate(client.getUserId())));
	}

	/** Closes and anonymises the account, keeps its records (D-38). */
	@RequiresPermission(Permission.ACCOUNTS_CLOSE)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> close(@PathVariable String id) {
		users.closeAndAnonymise(clients.require(id).getUserId());
		return ApiResponse.message("Account closed");
	}
}
