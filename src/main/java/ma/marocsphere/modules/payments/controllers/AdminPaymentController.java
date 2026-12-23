package ma.marocsphere.modules.payments.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.payments.dto.PaymentViews;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every payment, for the back office (3.12, D-67): read only. Refunds go through what was paid
 * for ({@code POST /api/admin/reservations/{id}/refund}), so the booking stays in step.
 */
@RestController
@RequestMapping("/api/admin/payments")
@StaffOnly
public class AdminPaymentController {

	private final PaymentService payments;

	public AdminPaymentController(PaymentService payments) {
		this.payments = payments;
	}

	/** {@code purposeId}: the booking (or, with 3.13, the order). */
	@RequiresPermission(Permission.PAYMENTS_VIEW)
	@GetMapping
	public ApiResponse<List<PaymentViews.AdminPayment>> list(@Valid PageQuery paging,
			@RequestParam(required = false) PaymentStatus status,
			@RequestParam(required = false) Payment.Purpose purpose,
			@RequestParam(required = false) String purposeId) {
		Page<Payment> page = payments.page(status, purpose, purposeId,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(page.getContent().stream().map(PaymentViews.AdminPayment::of).toList(),
				PageMeta.from(page));
	}

	@RequiresPermission(Permission.PAYMENTS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<PaymentViews.AdminPayment> get(@PathVariable String id) {
		return ApiResponse.ok(PaymentViews.AdminPayment.of(payments.require(id)));
	}
}
