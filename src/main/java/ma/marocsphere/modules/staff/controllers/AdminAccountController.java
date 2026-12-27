package ma.marocsphere.modules.staff.controllers;

import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.staff.services.StaffService;
import ma.marocsphere.modules.users.dto.AccountSummary;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What staff do to an account whatever its role, by the account's id ({@code account.userId}), not its
 * profile's. The permission depends on that role, so {@link StaffService} checks it.
 */
@RestController
@RequestMapping("/api/admin/accounts")
@StaffOnly
public class AdminAccountController {

	private final StaffService staff;

	public AdminAccountController(StaffService staff) {
		this.staff = staff;
	}

	/** Confirms the address by hand, for someone who never receives the link (P1.4, D-84). */
	@PutMapping("/{id}/email-verified")
	@RequiresPermission(inService = true)
	public ApiResponse<AccountSummary> confirmEmail(@PathVariable String id) {
		return ApiResponse.ok(AccountSummary.of(staff.confirmEmail(id)));
	}

	/** Removes the "undeliverable" mark: mail is sent to the address again (P1.1, D-79). */
	@DeleteMapping("/{id}/email-undeliverable")
	@RequiresPermission(inService = true)
	public ApiResponse<AccountSummary> clearEmailUndeliverable(@PathVariable String id) {
		return ApiResponse.ok(AccountSummary.of(staff.clearEmailUndeliverable(id)));
	}
}
