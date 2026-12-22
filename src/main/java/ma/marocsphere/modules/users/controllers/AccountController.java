package ma.marocsphere.modules.users.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.AccountResponse;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/account}: what every signed-in user can do with their own account, whatever the
 * role. The password is changed at {@code PUT /api/account/password} (auth module).
 */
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
		return ApiResponse.ok(view(users.requireById(jwt.getSubject())));
	}

	/** Names, phone, nationality, language. Replaces all of them (inventory #39, own part). */
	@PutMapping("/me")
	public ApiResponse<AccountResponse> update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AccountFields body) {
		return ApiResponse.ok(view(users.updateIdentity(jwt.getSubject(), body)));
	}

	private AccountResponse view(User user) {
		return AccountResponse.of(user, users.profileId(user).orElse(null));
	}
}
