package ma.marocsphere.modules.shipping.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.services.OrderViewer;
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.shipping.models.ShipmentStatus;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Parcels, for the back office (3.13). Reading needs ORDERS_VIEW; asking the carrier again
 * now, rather than waiting for the 2-hour tracking job, needs SHIPMENTS_MANAGE.
 */
@RestController
@RequestMapping("/api/admin/shipments")
@StaffOnly
public class AdminShipmentController {

	private final ShipmentService shipments;
	private final OrderViewer viewer;

	public AdminShipmentController(ShipmentService shipments, OrderViewer viewer) {
		this.shipments = shipments;
		this.viewer = viewer;
	}

	@RequiresPermission(Permission.ORDERS_VIEW)
	@GetMapping
	public ApiResponse<List<OrderDtos.ShipmentView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) ShipmentStatus status,
			@RequestParam(required = false) String trackingNumber) {
		Page<Shipment> page = shipments.page(status, trackingNumber,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(page.getContent().stream().map(viewer::shipment).toList(), PageMeta.from(page));
	}

	@RequiresPermission(Permission.ORDERS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<OrderDtos.ShipmentView> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.shipment(shipments.require(id)));
	}

	@RequiresPermission(Permission.SHIPMENTS_MANAGE)
	@PostMapping("/{id}/refresh")
	public ApiResponse<OrderDtos.ShipmentView> refresh(@PathVariable String id) {
		return ApiResponse.ok(viewer.shipment(shipments.refresh(shipments.require(id))));
	}
}
