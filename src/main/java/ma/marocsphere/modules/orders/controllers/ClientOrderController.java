package ma.marocsphere.modules.orders.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.orders.services.OrderViewer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The client's orders (3.13), newest first, with their tracking. */
@RestController
@RequestMapping("/api/client/orders")
@PreAuthorize("hasRole('CLIENT')")
public class ClientOrderController {

	private final OrderService orders;
	private final OrderViewer viewer;

	public ClientOrderController(OrderService orders, OrderViewer viewer) {
		this.orders = orders;
		this.viewer = viewer;
	}

	@GetMapping
	public ApiResponse<List<OrderDtos.OrderView>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) OrderStatus status) {
		Page<Order> page = orders.page(new OrderService.Filter(status, orders.clientIdOf(jwt.getSubject()), null, null,
				null), paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(viewer.views(page.getContent(), OrderViewer.Audience.CLIENT), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<OrderDtos.OrderView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(orders.clientOrder(jwt.getSubject(), id), OrderViewer.Audience.CLIENT));
	}

	/** Until it ships, free: everything paid is refunded (D-44). */
	@PostMapping("/{id}/cancel")
	public ApiResponse<OrderDtos.OrderView> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) OrderDtos.CancelRequest body) {
		return ApiResponse.ok(viewer.view(orders.clientCancel(jwt.getSubject(), id, body == null ? null : body.reason()),
				OrderViewer.Audience.CLIENT));
	}
}
