package ma.marocsphere.modules.cart.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.cart.dto.CartDtos;
import ma.marocsphere.modules.cart.services.CartService;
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

/** The client's cart (3.11, ADR-002 D-4). Every call answers the whole cart, grouped per artisan. */
@RestController
@RequestMapping("/api/client/cart")
@PreAuthorize("hasRole('CLIENT')")
public class ClientCartController {

	private final CartService cart;

	public ClientCartController(CartService cart) {
		this.cart = cart;
	}

	@GetMapping
	public ApiResponse<CartDtos.CartView> get(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(cart.view(jwt.getSubject()));
	}

	/** Empties the cart. */
	@DeleteMapping
	public ApiResponse<CartDtos.CartView> clear(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(cart.clear(jwt.getSubject()), "Cart emptied");
	}

	/** Adds the product or sets its quantity (the quantity wanted, not an increment). */
	@PutMapping("/items/{productId}")
	public ApiResponse<CartDtos.CartView> set(@AuthenticationPrincipal Jwt jwt, @PathVariable String productId,
			@Valid @RequestBody CartDtos.SetQuantity body) {
		return ApiResponse.ok(cart.setQuantity(jwt.getSubject(), productId, body.quantity()));
	}

	@DeleteMapping("/items/{productId}")
	public ApiResponse<CartDtos.CartView> remove(@AuthenticationPrincipal Jwt jwt, @PathVariable String productId) {
		return ApiResponse.ok(cart.remove(jwt.getSubject(), productId));
	}

	/** The visitor's cart, sent once right after sign-in (D-66). */
	@PostMapping("/merge")
	public ApiResponse<CartDtos.MergeResult> merge(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CartDtos.MergeRequest body) {
		return ApiResponse.ok(cart.merge(jwt.getSubject(), body.items()));
	}
}
