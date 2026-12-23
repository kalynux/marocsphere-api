package ma.marocsphere.modules.orders.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.services.CheckoutService;
import ma.marocsphere.modules.orders.services.OrderViewer;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checkout (3.13): a quote for one of the client's addresses, then the orders and the payment.
 * The client's browser pays with {@code payment.clientSecret}, as for a booking.
 */
@RestController
@RequestMapping("/api/client/checkout")
@PreAuthorize("hasRole('CLIENT')")
public class ClientCheckoutController {

	private final CheckoutService checkouts;
	private final OrderViewer viewer;

	public ClientCheckoutController(CheckoutService checkouts, OrderViewer viewer) {
		this.checkouts = checkouts;
		this.viewer = viewer;
	}

	@PostMapping("/quote")
	public ApiResponse<OrderDtos.QuoteView> quote(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody OrderDtos.QuoteRequest body) {
		return ApiResponse.ok(checkouts.quote(jwt.getSubject(), body.addressId()));
	}

	/** Sent again with the same quote: the same checkout (201 both times). */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<OrderDtos.CheckoutView> checkout(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody OrderDtos.CheckoutRequest body) {
		return ApiResponse.ok(viewer.checkout(checkouts.checkout(jwt.getSubject(), body.quoteId())));
	}

	@GetMapping("/{checkoutId}")
	public ApiResponse<OrderDtos.CheckoutView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String checkoutId) {
		return ApiResponse.ok(viewer.checkout(checkouts.checkoutOf(jwt.getSubject(), checkoutId)));
	}
}
