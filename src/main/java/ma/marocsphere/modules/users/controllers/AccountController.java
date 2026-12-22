package ma.marocsphere.modules.users.controllers;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.users.dto.AccountResponse;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/account}: what every signed-in user can do with their own account, whatever the role. */
@RestController
@RequestMapping("/api/account")
@PreAuthorize("isAuthenticated()")
public class AccountController {

	private final UserService users;

	public AccountController(UserService users) {
		this.users = users;
	}

	/** Who is signed in. The frontends call it on load to know whether the cookie is still good. */
	@GetMapping("/me")
	public ApiResponse<AccountResponse> me(@AuthenticationPrincipal Jwt jwt) {
		User user = users.requireById(jwt.getSubject());
		return ApiResponse.ok(AccountResponse.of(user, users.profileId(user).orElse(null)));
	}
}
