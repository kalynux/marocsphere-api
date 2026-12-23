package ma.marocsphere.modules.orders.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.orders.services.OrderViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every order, for the back office (3.13, D-68). Cancelling before shipping needs ORDERS_CANCEL;
 * refunding a damaged or lost parcel (D-44) needs ORDERS_REFUND.
 */
@RestController
@RequestMapping("/api/admin/orders")
@StaffOnly
public class AdminOrderController {

	private final OrderService orders;
	private final OrderViewer viewer;
	private final StaffAccess staff;

	public AdminOrderController(OrderService orders, OrderViewer viewer, StaffAccess staff) {
		this.orders = orders;
		this.viewer = viewer;
		this.staff = staff;
	}

	@RequiresPermission(Permission.ORDERS_VIEW)
	@GetMapping
	public ApiResponse<List<OrderDtos.OrderView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) OrderStatus status, @RequestParam(required = false) String clientId,
			@RequestParam(required = false) String artisanId, @RequestParam(required = false) String checkoutId,
			@RequestParam(required = false) String reference) {
		Page<Order> page = orders.page(new OrderService.Filter(status, clientId, artisanId, checkoutId, reference),
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(viewer.views(page.getContent(), OrderViewer.Audience.STAFF), PageMeta.from(page));
	}

	@RequiresPermission(Permission.ORDERS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<OrderDtos.OrderView> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.view(orders.require(id), OrderViewer.Audience.STAFF));
	}

	/** Before it ships; {@code refundAmount} left out refunds everything. */
	@RequiresPermission(Permission.ORDERS_CANCEL)
	@PostMapping("/{id}/cancel")
	public ApiResponse<OrderDtos.OrderView> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody OrderDtos.AdminCancelRequest body) {
		Order o = orders.adminCancel(jwt.getSubject(), staff.caller().getRole(), id, body.reason(), body.refundAmount());
		staff.note("order", Map.of("reference", o.getReference(), "refunded", o.getRefundedAmount()));
		return ApiResponse.ok(viewer.view(o, OrderViewer.Audience.STAFF));
	}

	/** A damaged or lost parcel: gives back {@code amount} without moving the order. */
	@RequiresPermission(Permission.ORDERS_REFUND)
	@PostMapping("/{id}/refund")
	public ApiResponse<OrderDtos.OrderView> refund(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody OrderDtos.RefundRequest body) {
		Order o = orders.adminRefund(jwt.getSubject(), id, body.amount(), body.reason());
		staff.note("order", Map.of("reference", o.getReference(), "amount", body.amount()));
		return ApiResponse.ok(viewer.view(o, OrderViewer.Audience.STAFF));
	}
}
