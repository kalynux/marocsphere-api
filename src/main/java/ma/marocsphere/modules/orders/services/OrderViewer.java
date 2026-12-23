package ma.marocsphere.modules.orders.services;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.marocsphere.core.storage.StoredFiles;
import ma.marocsphere.modules.catalog.dto.ProductViews.ArtisanRef;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.orders.dto.OrderDtos;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Builds what each side sees of an order (see {@link OrderDtos.OrderView}). */
@Component
public class OrderViewer {

	/** Who looks: what they see differs. */
	public enum Audience {
		CLIENT, ARTISAN, STAFF
	}

	private final ProductViewer products;
	private final UserService users;
	private final PaymentService payments;
	private final StoredFiles files;
	private final MongoTemplate mongo;

	public OrderViewer(ProductViewer products, UserService users, PaymentService payments, StoredFiles files,
			MongoTemplate mongo) {
		this.products = products;
		this.users = users;
		this.payments = payments;
		this.files = files;
		this.mongo = mongo;
	}

	public OrderDtos.OrderView view(Order o, Audience audience) {
		return views(List.of(o), audience).getFirst();
	}

	public List<OrderDtos.OrderView> views(List<Order> orders, Audience audience) {
		if (orders.isEmpty()) {
			return List.of();
		}
		Map<String, ArtisanRef> artisans = products.artisanRefs(orders.stream().map(Order::getArtisanId).distinct().toList());
		Map<String, User> clients = audience == Audience.CLIENT ? Map.of()
				: users.findByIds(orders.stream().map(Order::getClientUserId).distinct().toList());
		Map<String, Shipment> parcels = shipmentsOf(orders.stream().map(Order::getShipmentId).toList());
		Map<String, Payment> paying = audience == Audience.CLIENT
				? payments.findByIds(orders.stream()
					.filter(o -> o.getStatus() == OrderStatus.AWAITING_PAYMENT)
					.map(Order::getPaymentId)
					.toList())
				: Map.of();
		return orders.stream().map(o -> view(o, audience, artisans, clients, parcels, paying)).toList();
	}

	public OrderDtos.CheckoutView checkout(CheckoutService.Checkout c) {
		List<Order> orders = c.orders();
		Payment p = c.payment();
		OrderDtos.PaymentRef ref = p == null ? null
				: new OrderDtos.PaymentRef(p.getId(), p.getProvider(), p.getStatus(),
						p.getStatus() == PaymentStatus.REQUIRES_PAYMENT ? p.getClientSecret() : null);
		return new OrderDtos.CheckoutView(c.checkoutId(), views(orders, Audience.CLIENT),
				orders.stream().mapToLong(Order::getTotal).sum(), CheckoutService.CURRENCY,
				orders.isEmpty() ? null : orders.getFirst().getPaymentDueBy(), ref);
	}

	public OrderDtos.ShipmentView shipment(Shipment s) {
		return new OrderDtos.ShipmentView(s.getId(), s.getOrderId(), s.getOrderReference(), s.getCarrier(), s.getService(),
				s.getTrackingNumber(), s.getStatus(), s.getEvents(), s.isInternational(), s.getParcel(), s.getFrom(),
				s.getTo(), s.getPickupReference(), s.getPickupDate(), s.getLastPolledAt(), s.getDeliveredAt(),
				s.getCreatedAt());
	}

	private OrderDtos.OrderView view(Order o, Audience audience, Map<String, ArtisanRef> artisans,
			Map<String, User> clients, Map<String, Shipment> parcels, Map<String, Payment> paying) {
		User u = clients.get(o.getClientUserId());
		OrderDtos.PersonRef client = audience == Audience.CLIENT || u == null ? null
				: new OrderDtos.PersonRef(o.getClientId(), u.getId(), u.getFirstName(), u.getLastName());
		Shipment s = o.getShipmentId() == null ? null : parcels.get(o.getShipmentId());
		OrderDtos.TrackingView tracking = s == null ? null
				: new OrderDtos.TrackingView(s.getCarrier(), s.getService(), s.getTrackingNumber(), s.getStatus(),
						s.getEvents(), audience == Audience.CLIENT ? null : s.getPickupDate());
		Payment p = paying.get(o.getPaymentId());
		String secret = p != null && p.getStatus() == PaymentStatus.REQUIRES_PAYMENT ? p.getClientSecret() : null;
		boolean staff = audience == Audience.STAFF;
		return new OrderDtos.OrderView(o.getId(), o.getReference(), o.getCheckoutId(), artisans.get(o.getArtisanId()),
				client, o.getItems().stream().map(this::item).toList(), o.getItemsSubtotal(), o.getShippingFee(),
				o.getTotal(), o.getCurrency(), audience == Audience.CLIENT ? null : o.getCommissionPercent(),
				o.getShippingAddress(), o.getShipping(), o.getStatus(), o.getPaymentStatus(), o.getPaymentDueBy(),
				o.getPaidAt(), o.getShipBy(), o.getShippedAt(), o.getDeliveredAt(), tracking, o.getRefundedAmount(),
				o.getCancellationReason(), o.getCancelledBy(), secret, staff ? o.getStatusHistory() : null,
				staff ? o.getRefunds() : null, staff ? o.getPaymentId() : null, o.getCreatedAt(), o.getUpdatedAt());
	}

	private OrderDtos.ItemView item(Order.Item i) {
		return new OrderDtos.ItemView(i.productId(), i.name(), i.imageKey() == null ? null : files.url(i.imageKey()),
				i.unitPrice(), i.quantity(), i.lineTotal());
	}

	private Map<String, Shipment> shipmentsOf(Collection<String> ids) {
		List<String> valid = ids.stream().filter(id -> id != null).distinct().toList();
		if (valid.isEmpty()) {
			return Map.of();
		}
		return mongo.find(Query.query(Criteria.where("_id").in(valid.stream().map(ObjectId::new).toList())),
				Shipment.class).stream().collect(Collectors.toMap(Shipment::getId, Function.identity()));
	}
}
