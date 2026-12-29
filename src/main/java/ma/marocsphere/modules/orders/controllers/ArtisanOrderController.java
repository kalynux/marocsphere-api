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
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.shipping.models.ShippingLabel;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/**
 * The artisan's orders (3.13): paid ones only, to ship within {@code ORDER_SHIP_DAYS} (no
 * acceptance step, D-43). Shipping books the carrier and makes the label to print.
 */
@RestController
@RequestMapping("/api/artisan/orders")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanOrderController {

	private final OrderService orders;
	private final OrderViewer viewer;
	private final ShipmentService shipments;

	public ArtisanOrderController(OrderService orders, OrderViewer viewer, ShipmentService shipments) {
		this.orders = orders;
		this.viewer = viewer;
		this.shipments = shipments;
	}

	/** Oldest deadline first when filtering {@code TO_SHIP}; otherwise newest first. */
	@GetMapping
	public ApiResponse<List<OrderDtos.OrderView>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) OrderStatus status) {
		Sort sort = status == OrderStatus.TO_SHIP ? Sort.by("shipBy", "_id")
				: Sort.by(Sort.Direction.DESC, "createdAt", "_id");
		Page<Order> page = orders.artisanPage(jwt.getSubject(), status, paging.pageable(sort));
		return ApiResponse.page(viewer.views(page.getContent(), OrderViewer.Audience.ARTISAN), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<OrderDtos.OrderView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(orders.artisanOrder(jwt.getSubject(), id), OrderViewer.Audience.ARTISAN));
	}

	/** Books the parcel: give {@code parcel} if the box differs from the products' own sizes. */
	@PostMapping("/{id}/ship")
	public ApiResponse<OrderDtos.OrderView> ship(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) OrderDtos.ShipRequest body) {
		return ApiResponse.ok(viewer.view(orders.ship(jwt.getSubject(), id, body == null ? null : body.parcel()),
				OrderViewer.Audience.ARTISAN));
	}

	/** The label to print and stick on the parcel (a PDF). */
	@GetMapping("/{id}/label")
	public ResponseEntity<byte[]> label(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		Order o = orders.artisanOrder(jwt.getSubject(), id);
		ShippingLabel label = shipments.label(shipmentOf(o));
		return paper("label-" + o.getReference() + ".pdf", label.getContentType(), label.getContent());
	}

	/** The commercial invoice, to print and put with a parcel that leaves Morocco (a PDF, D-97). */
	@GetMapping("/{id}/commercial-invoice")
	public ResponseEntity<byte[]> commercialInvoice(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		Order o = orders.artisanOrder(jwt.getSubject(), id);
		return paper("commercial-invoice-" + o.getReference() + ".pdf", MediaType.APPLICATION_PDF_VALUE,
				shipments.commercialInvoice(shipmentOf(o)));
	}

	private Shipment shipmentOf(Order o) {
		return o.getShipmentId() == null ? null : shipments.find(o.getShipmentId()).orElse(null);
	}

	/** Never cached: these papers carry the client's name, address and phone. */
	private static ResponseEntity<byte[]> paper(String filename, String contentType, byte[] content) {
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(contentType))
			.cacheControl(CacheControl.noStore())
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline().filename(filename).build().toString())
			.body(content);
	}

	/** Cannot send it: the client gets everything back. {@code reason} is required. */
	@PostMapping("/{id}/cancel")
	public ApiResponse<OrderDtos.OrderView> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody OrderDtos.CancelRequest body) {
		return ApiResponse.ok(viewer.view(orders.artisanCancel(jwt.getSubject(), id, body.reason()),
				OrderViewer.Audience.ARTISAN));
	}
}
