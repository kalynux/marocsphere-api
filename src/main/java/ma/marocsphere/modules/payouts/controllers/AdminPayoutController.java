package ma.marocsphere.modules.payouts.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.payouts.dto.PayoutDtos;
import ma.marocsphere.modules.payouts.models.Payout;
import ma.marocsphere.modules.payouts.models.PayoutStatus;
import ma.marocsphere.modules.payouts.services.PayoutService;
import ma.marocsphere.modules.payouts.services.PayoutViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Payouts to artisans and guides (3.12, D-67). Reading needs PAYOUTS_VIEW and shows the RIB
 * masked; making payouts needs PAYOUTS_MANAGE (SUPER_ADMIN by default), which also shows it whole.
 */
@RestController
@RequestMapping("/api/admin/payouts")
@StaffOnly
public class AdminPayoutController {

	private final PayoutService payouts;
	private final PayoutViewer viewer;
	private final StaffAccess staff;

	public AdminPayoutController(PayoutService payouts, PayoutViewer viewer, StaffAccess staff) {
		this.payouts = payouts;
		this.viewer = viewer;
		this.staff = staff;
	}

	@RequiresPermission(Permission.PAYOUTS_VIEW)
	@GetMapping
	public ApiResponse<List<PayoutDtos.PayoutView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) ProviderType beneficiaryType,
			@RequestParam(required = false) String beneficiaryId, @RequestParam(required = false) PayoutStatus status) {
		Page<Payout> page = payouts.page(beneficiaryType, beneficiaryId, status,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(viewer.payouts(page.getContent(), fullRib()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.PAYOUTS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<PayoutDtos.PayoutView> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.payout(payouts.require(id), fullRib()));
	}

	/** Pays one artisan or guide everything released. */
	@RequiresPermission(Permission.PAYOUTS_MANAGE)
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<PayoutDtos.PayoutView> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody PayoutDtos.CreateRequest body) {
		Payout p = payouts.create(body.beneficiaryType(), body.beneficiaryId(), jwt.getSubject());
		staff.note("payout", Map.of("reference", p.getReference(), "amount", p.getAmount()));
		return ApiResponse.ok(viewer.payout(p, true));
	}

	/** A payout for everyone owed something who has a bank account; the rest are listed. */
	@RequiresPermission(Permission.PAYOUTS_MANAGE)
	@PostMapping("/run")
	public ApiResponse<PayoutDtos.RunResult> run(@AuthenticationPrincipal Jwt jwt) {
		PayoutService.Run run = payouts.run(jwt.getSubject());
		Map<String, String> names = viewer.names(run.skipped().stream().map(PayoutService.Skip::userId).toList());
		staff.note("created", run.created().size());
		return ApiResponse.ok(new PayoutDtos.RunResult(viewer.payouts(run.created(), true),
				run.skipped()
					.stream()
					.map(s -> new PayoutDtos.Skipped(s.type(), s.beneficiaryId(), names.get(s.userId()), s.amount(),
							s.reason()))
					.toList()));
	}

	@RequiresPermission(Permission.PAYOUTS_MANAGE)
	@PostMapping("/{id}/mark-paid")
	public ApiResponse<PayoutDtos.PayoutView> markPaid(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody PayoutDtos.MarkPaidRequest body) {
		return ApiResponse.ok(viewer.payout(payouts.markPaid(id, body.bankReference(), jwt.getSubject()), true));
	}

	@RequiresPermission(Permission.PAYOUTS_MANAGE)
	@PostMapping("/{id}/mark-failed")
	public ApiResponse<PayoutDtos.PayoutView> markFailed(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody PayoutDtos.MarkFailedRequest body) {
		return ApiResponse.ok(viewer.payout(payouts.markFailed(id, body.reason(), jwt.getSubject()), true));
	}

	private boolean fullRib() {
		return staff.has(Permission.PAYOUTS_MANAGE);
	}
}
