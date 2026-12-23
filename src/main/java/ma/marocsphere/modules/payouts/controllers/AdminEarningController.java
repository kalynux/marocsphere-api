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
import ma.marocsphere.modules.payouts.models.Earning;
import ma.marocsphere.modules.payouts.models.EarningStatus;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.payouts.services.PayoutService;
import ma.marocsphere.modules.payouts.services.PayoutViewer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The earnings ledger, for the back office (3.12, D-67). */
@RestController
@RequestMapping("/api/admin/earnings")
@StaffOnly
public class AdminEarningController {

	private final EarningService earnings;
	private final PayoutService payouts;
	private final PayoutViewer viewer;

	public AdminEarningController(EarningService earnings, PayoutService payouts, PayoutViewer viewer) {
		this.earnings = earnings;
		this.payouts = payouts;
		this.viewer = viewer;
	}

	@RequiresPermission(Permission.EARNINGS_VIEW)
	@GetMapping
	public ApiResponse<List<PayoutDtos.EarningView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) ProviderType beneficiaryType,
			@RequestParam(required = false) String beneficiaryId, @RequestParam(required = false) EarningStatus status,
			@RequestParam(required = false) String reservationId, @RequestParam(required = false) String orderId,
			@RequestParam(required = false) String payoutId) {
		Page<Earning> page = earnings.page(
				new EarningService.Filter(beneficiaryType, beneficiaryId, status, reservationId, orderId, payoutId),
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(PayoutViewer.earnings(page.getContent()), PageMeta.from(page));
	}

	/** Who is owed what now (released, not yet in a payout), largest first. */
	@RequiresPermission(Permission.EARNINGS_VIEW)
	@GetMapping("/due")
	public ApiResponse<List<PayoutDtos.Due>> due() {
		List<PayoutService.DueLine> lines = payouts.due();
		Map<String, String> names = viewer.names(lines.stream().map(PayoutService.DueLine::userId).toList());
		return ApiResponse.ok(lines.stream()
			.map(l -> new PayoutDtos.Due(l.type(), l.beneficiaryId(), names.get(l.userId()), l.currency(), l.amount(),
					l.earnings(), l.hasAccount()))
			.toList());
	}
}
