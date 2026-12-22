package ma.marocsphere.modules.clients.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.AddressRequest;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.clients.dto.ClientResponse;
import ma.marocsphere.modules.clients.services.ClientService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/client}: the signed-in client's own profile and delivery addresses. Names and phone
 * are edited at {@code PUT /api/account/me}.
 */
@RestController
@RequestMapping("/api/client")
@PreAuthorize("hasRole('CLIENT')")
public class ClientController {

	private final ClientService clients;

	public ClientController(ClientService clients) {
		this.clients = clients;
	}

	/** Inventory #35. */
	@GetMapping("/me")
	public ApiResponse<ClientResponse> me(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(clients.view(clients.requireOwn(jwt.getSubject())));
	}

	@GetMapping("/addresses")
	public ApiResponse<List<Address>> addresses(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(clients.requireOwn(jwt.getSubject()).getAddresses());
	}

	@PostMapping("/addresses")
	public ResponseEntity<ApiResponse<Address>> addAddress(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody AddressRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(clients.addAddress(jwt.getSubject(), body)));
	}

	@PutMapping("/addresses/{addressId}")
	public ApiResponse<Address> updateAddress(@AuthenticationPrincipal Jwt jwt, @PathVariable String addressId,
			@Valid @RequestBody AddressRequest body) {
		return ApiResponse.ok(clients.updateAddress(jwt.getSubject(), addressId, body));
	}

	@DeleteMapping("/addresses/{addressId}")
	public ApiResponse<Void> deleteAddress(@AuthenticationPrincipal Jwt jwt, @PathVariable String addressId) {
		clients.deleteAddress(jwt.getSubject(), addressId);
		return ApiResponse.message("Address deleted");
	}
}
