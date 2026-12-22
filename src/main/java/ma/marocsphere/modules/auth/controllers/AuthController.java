package ma.marocsphere.modules.auth.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import ma.marocsphere.api.SecurityConfig;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.auth.dto.LoginRequest;
import ma.marocsphere.modules.auth.dto.RegisterRequest;
import ma.marocsphere.modules.auth.dto.SessionResponse;
import ma.marocsphere.modules.auth.services.AuthService;
import ma.marocsphere.modules.auth.services.SessionCookies;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/auth}: open to anyone, and any token sent here is ignored (so a stale cookie never
 * blocks signing in again). Login and sign-up answer with the session cookie (D-40) and the
 * signed-in user; the frontend then sends the user to the dashboard of their role (D-36).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService auth;
	private final SessionCookies cookies;

	public AuthController(AuthService auth, SessionCookies cookies) {
		this.auth = auth;
		this.cookies = cookies;
	}

	@PostMapping("/register")
	public ResponseEntity<ApiResponse<SessionResponse>> register(@Valid @RequestBody RegisterRequest body) {
		AuthService.Session session = auth.register(body);
		return ResponseEntity.status(HttpStatus.CREATED)
			.header(HttpHeaders.SET_COOKIE, cookies.open(session.token()))
			.body(ApiResponse.ok(session.body()));
	}

	@PostMapping("/login")
	public ResponseEntity<ApiResponse<SessionResponse>> login(@Valid @RequestBody LoginRequest body) {
		AuthService.Session session = auth.login(body.email(), body.password());
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, cookies.open(session.token()))
			.body(ApiResponse.ok(session.body()));
	}

	/** Always 200 and always clears the cookie, even with no session or an expired one. */
	@PostMapping("/logout")
	public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
		auth.logout(tokenOf(request));
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, cookies.clear())
			.body(ApiResponse.message("Signed out"));
	}

	private static String tokenOf(HttpServletRequest request) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
			return header.substring(7).trim();
		}
		return SecurityConfig.sessionCookie(request);
	}
}
