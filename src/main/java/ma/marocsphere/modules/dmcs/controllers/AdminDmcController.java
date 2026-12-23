package ma.marocsphere.modules.dmcs.controllers;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.dmcs.dto.DmcDtos.DmcResponse;
import ma.marocsphere.modules.dmcs.dto.DmcDtos;
import ma.marocsphere.modules.dmcs.services.DmcService;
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

/**
 * {@code /api/admin/dmcs} (inventory #51, #53–#55). No suspend: a DMC cannot sign
 * in anyway (D-36). Each route's permission: docs/ADMIN-PERMISSIONS.md.
 */
@RestController
@RequestMapping("/api/admin/dmcs")
@StaffOnly
public class AdminDmcController {

	private final DmcService dmcs;
	private final UserService users;

	public AdminDmcController(DmcService dmcs, UserService users) {
		this.dmcs = dmcs;
		this.users = users;
	}

	@RequiresPermission(Permission.ACCOUNTS_VIEW)
	@GetMapping
	public ApiResponse<List<DmcResponse>> list(@Valid PageQuery paging, @RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) String q) {
		Page<DmcResponse> page = dmcs.adminPage(status, q, paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.getContent().stream().filter(Objects::nonNull).toList(), PageMeta.from(page));
	}

	/** One account, for a page that is opened by its address or reloaded. Closed ones too. */
	@RequiresPermission(Permission.ACCOUNTS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<DmcResponse> get(@PathVariable String id) {
		return ApiResponse.ok(dmcs.view(dmcs.require(id)));
	}

	@RequiresPermission(Permission.ACCOUNTS_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<DmcResponse>> create(@Valid @RequestBody DmcDtos.Create body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(dmcs.create(body)));
	}

	@RequiresPermission(Permission.ACCOUNTS_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<DmcResponse> update(@PathVariable String id, @Valid @RequestBody DmcDtos.Update body) {
		return ApiResponse.ok(dmcs.update(id, body.account(), body.profile()));
	}

	/** Closes and anonymises the contact's account, keeps the company and its links (D-38). */
	@RequiresPermission(Permission.ACCOUNTS_CLOSE)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> close(@PathVariable String id) {
		users.closeAndAnonymise(dmcs.require(id).getUserId());
		return ApiResponse.message("Account closed");
	}
}
