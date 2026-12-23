package ma.marocsphere.modules.payouts.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.dto.PayoutDtos;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.models.PayoutStatus;
import ma.marocsphere.modules.payouts.services.Beneficiaries;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.payouts.services.PayoutAccountService;
import ma.marocsphere.modules.payouts.services.PayoutService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/artisan}: the signed-in artisan's earnings, payouts and bank account (3.12, D-67). */
@RestController
@RequestMapping("/api/artisan")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanPayoutController {

	private final ProviderPayouts routes;

	public ArtisanPayoutController(Beneficiaries beneficiaries, EarningService earnings, PayoutService payouts,
			PayoutAccountService accounts) {
		this.routes = new ProviderPayouts(ProviderType.ARTISAN, beneficiaries, earnings, payouts, accounts);
	}

	@GetMapping("/earnings")
	public ApiResponse<List<PayoutDtos.EarningView>> earnings(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) EarningStatus status) {
		return routes.earnings(jwt.getSubject(), paging, status);
	}

	@GetMapping("/earnings/summary")
	public ApiResponse<List<PayoutDtos.Summary>> summary(@AuthenticationPrincipal Jwt jwt) {
		return routes.summary(jwt.getSubject());
	}

	@GetMapping("/payouts")
	public ApiResponse<List<PayoutDtos.PayoutView>> payouts(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) PayoutStatus status) {
		return routes.payouts(jwt.getSubject(), paging, status);
	}

	@GetMapping("/payouts/{id}")
	public ApiResponse<PayoutDtos.PayoutView> payout(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return routes.payout(jwt.getSubject(), id);
	}

	@GetMapping("/payout-account")
	public ApiResponse<PayoutDtos.AccountView> account(@AuthenticationPrincipal Jwt jwt) {
		return routes.account(jwt.getSubject());
	}

	/** Needs the account's password ({@code currentPassword}); the artisan gets a notification. */
	@PutMapping("/payout-account")
	public ApiResponse<PayoutDtos.AccountView> saveAccount(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody PayoutDtos.AccountRequest body) {
		return routes.saveAccount(jwt.getSubject(), body);
	}
}
