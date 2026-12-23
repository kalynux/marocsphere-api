package ma.marocsphere.modules.staff.controllers;

import java.util.List;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.staff.dto.StaffDtos;
import ma.marocsphere.modules.staff.services.StaffAccess;
import ma.marocsphere.modules.users.models.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/account/permissions} (3.10): the caller's level and effective permissions, so the
 * admin dashboard shows only the buttons that will work. Empty for the marketplace's users.
 */
@RestController
@RequestMapping("/api/account/permissions")
public class AccountPermissionsController {

	private final StaffAccess access;

	public AccountPermissionsController(StaffAccess access) {
		this.access = access;
	}

	@GetMapping
	public ApiResponse<StaffDtos.MyPermissions> mine() {
		User me = access.caller();
		return ApiResponse.ok(new StaffDtos.MyPermissions(me.getRole(), me.getRole().level(), me.getRole().isStaff(),
				List.copyOf(StaffAccess.permissionsOf(me))));
	}
}
