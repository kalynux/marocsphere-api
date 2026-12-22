package ma.marocsphere.modules.auth.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.ChangePasswordRequest;
import ma.marocsphere.modules.auth.dto.SessionResponse;
import ma.marocsphere.modules.auth.services.AuthService;
import ma.marocsphere.modules.auth.services.SessionCookies;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code PUT /api/account/password}: under {@code /api/account} because the caller must be
 * signed in; in the auth module because it opens a new session. Every other session of the
 * account ends (another device, a stolen cookie); this one gets a fresh cookie.
 */
@RestController
@PreAuthorize("isAuthenticated()")
public class PasswordController {

	private final AuthService auth;
	private final SessionCookies cookies;

	public PasswordController(AuthService auth, SessionCookies cookies) {
		this.auth = auth;
		this.cookies = cookies;
	}

	@PutMapping("/api/account/password")
	public ResponseEntity<ApiResponse<SessionResponse>> change(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ChangePasswordRequest body) {
		AuthService.Session session = auth.changePassword(jwt.getSubject(), body.currentPassword(), body.newPassword());
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, cookies.open(session.token()))
			.body(ApiResponse.ok(session.body(), "Password changed"));
	}
}
