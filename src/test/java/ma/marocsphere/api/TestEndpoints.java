package ma.marocsphere.api;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only endpoints (they exist only on the test classpath) that exercise the skeleton's
 * envelope, error handling and security the way real module controllers will.
 */
@RestController
class TestEndpoints {

	record EchoRequest(@NotBlank String name, @Email String email) {
	}

	@PostMapping("/api/public/_test/echo")
	ApiResponse<EchoRequest> echo(@Valid @RequestBody EchoRequest body) {
		return ApiResponse.ok(body, "echoed");
	}

	@GetMapping("/api/public/_test/conflict")
	ApiResponse<Void> conflict() {
		throw new AppException(ErrorCode.CONFLICT, "Slot already booked", Map.of("slotId", "s1"));
	}

	@GetMapping("/api/public/_test/boom")
	ApiResponse<Void> boom() {
		throw new IllegalStateException("internal detail that must not leak");
	}

	/** What Spring throws when the visitor has left before the answer. */
	@GetMapping("/api/public/_test/left")
	ApiResponse<Void> left() throws java.io.IOException {
		throw new java.io.IOException("Broken pipe");
	}

	@GetMapping("/api/client/_test/me")
	ApiResponse<Map<String, String>> me(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(Map.of("userId", jwt.getSubject(), "role", jwt.getClaimAsString("role")));
	}

	@RequiresPermission(Permission.ACCOUNTS_CLOSE)
	@GetMapping("/api/admin/_test/admin-only")
	ApiResponse<String> adminOnly() {
		return ApiResponse.ok("ok");
	}
}
