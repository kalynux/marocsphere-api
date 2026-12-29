package ma.marocsphere.modules.shipping.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.shipping.carriers.ShippingCarrier;
import ma.marocsphere.modules.shipping.events.ShippingEvents;
import ma.marocsphere.modules.shipping.models.Shipment;
import ma.marocsphere.modules.shipping.models.ShipmentStatus;
import ma.marocsphere.modules.shipping.models.ShippingLabel;
import ma.marocsphere.modules.shipping.repositories.ShipmentRepository;
import ma.marocsphere.modules.shipping.repositories.ShippingLabelRepository;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * Shipping (3.13, ADR-002 D-6): prices, labels and tracking through the {@link ShippingCarrier}.
 * A carrier that cannot be reached answers {@code SHIPPING_UNAVAILABLE} and changes nothing.
 * When tracking says a parcel was delivered, had a problem or came back, {@link ShippingEvents}
 * tells the orders module.
 */
@Service
public class ShipmentService {

	private static final Logger log = LoggerFactory.getLogger(ShipmentService.class);

	/** How many parcels one run of the tracking job asks about. */
	static final int TRACK_BATCH = 200;

	/** The statuses an order hears about. */
	private static final Set<ShipmentStatus> TOLD = EnumSet.of(ShipmentStatus.DELIVERED, ShipmentStatus.EXCEPTION,
			ShipmentStatus.RETURNED);

	private final ShipmentRepository shipments;
	private final ShippingLabelRepository labels;
	private final MongoTemplate mongo;
	private final ShippingCarrier carrier;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	public ShipmentService(ShipmentRepository shipments, ShippingLabelRepository labels, MongoTemplate mongo,
			ShippingCarrier carrier, ApplicationEventPublisher events, Clock clock) {
		this.shipments = shipments;
		this.labels = labels;
		this.mongo = mongo;
		this.carrier = carrier;
		this.events = events;
		this.clock = clock;
	}

	/** {@code fake}, later {@code dhl}: kept on each order as quoted. */
	public String carrierName() {
		return carrier.name();
	}

	/** The price of sending this parcel (checkout). */
	public ShippingCarrier.Quote quote(ShippingCarrier.Parcel parcel, Address from, Address to) {
		try {
			return carrier.quote(parcel, ShippingCarrier.Place.of(from), ShippingCarrier.Place.of(to));
		}
		catch (RuntimeException ex) {
			throw unavailable("quote", null, ex);
		}
	}

	/**
	 * Books the parcel of this order with the carrier and keeps its label and commercial invoice. An order already
	 * shipped gets its shipment back: nothing is booked twice.
	 */
	public Shipment create(String orderId, String orderReference, ShippingCarrier.Parcel parcel, Address from,
			Address to, List<ShippingCarrier.Item> items) {
		Optional<Shipment> existing = shipments.findByOrderId(orderId);
		if (existing.isPresent()) {
			return existing.get();
		}
		ShippingCarrier.Created created;
		try {
			created = carrier.create(parcel, from, to, orderReference, items);
		}
		catch (RuntimeException ex) {
			throw unavailable("create", orderReference, ex);
		}
		Instant now = clock.instant();
		Shipment s = new Shipment();
		s.setId(new ObjectId().toHexString());
		s.setOrderId(orderId);
		s.setOrderReference(orderReference);
		s.setCarrier(carrier.name());
		s.setService(created.service());
		s.setTrackingNumber(created.trackingNumber());
		s.setInternational(!from.countryCode().equalsIgnoreCase(to.countryCode()));
		s.setParcel(parcel);
		s.setFrom(ShippingCarrier.Place.of(from));
		s.setTo(ShippingCarrier.Place.of(to));
		s.setPickupReference(created.pickupReference());
		s.setPickupDate(created.pickupDate());
		s.setEvents(List.of(new ShippingCarrier.TrackingEvent(ShipmentStatus.LABEL_CREATED, now, "Label created", null)));
		ShippingLabel label = labels.insert(new ShippingLabel(s.getId(), "application/pdf", created.label(),
				created.commercialInvoice(), now, now.plus(Duration.ofDays(ShippingLabel.KEEP_DAYS))));
		s.setLabelId(label.getId());
		try {
			return shipments.insert(s);
		}
		catch (DuplicateKeyException ex) {
			labels.deleteById(label.getId());
			return shipments.findByOrderId(orderId).orElseThrow(() -> ex);
		}
	}

	/**
	 * Asks the carrier where the parcel is. Tells the order when it reaches delivered, a
	 * problem, or back with the artisan.
	 */
	public Shipment refresh(Shipment s) {
		List<ShippingCarrier.TrackingEvent> tracked;
		try {
			tracked = carrier.track(s.getTrackingNumber());
		}
		catch (RuntimeException ex) {
			throw unavailable("track", s.getTrackingNumber(), ex);
		}
		Instant now = clock.instant();
		ShipmentStatus from = s.getStatus();
		s.setLastPolledAt(now);
		if (!tracked.isEmpty()) {
			s.setEvents(List.copyOf(tracked));
			ShippingCarrier.TrackingEvent last = tracked.getLast();
			s.setStatus(last.status());
			if (last.status() == ShipmentStatus.DELIVERED && s.getDeliveredAt() == null) {
				s.setDeliveredAt(last.at());
			}
		}
		Shipment saved;
		try {
			saved = shipments.save(s);
		}
		catch (OptimisticLockingFailureException ex) {
			throw new AppException(ErrorCode.CONFLICT, "The shipment changed meanwhile: try again");
		}
		if (saved.getStatus() != from && TOLD.contains(saved.getStatus())) {
			events.publishEvent(new ShippingEvents.StatusChanged(saved.getId(), saved.getOrderId(), from,
					saved.getStatus(), tracked.getLast().at()));
		}
		return saved;
	}

	/** The tracking job: the parcels still moving, the least recently asked first. */
	public int refreshMoving() {
		Query q = Query.query(Criteria.where("status").nin(ShipmentStatus.DELIVERED, ShipmentStatus.RETURNED))
			.with(Sort.by(Sort.Order.asc("lastPolledAt"), Sort.Order.asc("_id")))
			.limit(TRACK_BATCH);
		int done = 0;
		for (Shipment s : mongo.find(q, Shipment.class)) {
			try {
				refresh(s);
				done++;
			}
			catch (RuntimeException ex) {
				log.warn("tracking skipped {}: {}", s.getTrackingNumber(), ex.toString());
				JobRuns.itemFailed(s.getId(), ex);
			}
		}
		return done;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	public Shipment require(String id) {
		return find(id).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Shipment not found"));
	}

	public Optional<Shipment> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : shipments.findById(id);
	}

	public Optional<Shipment> findByOrderId(String orderId) {
		return orderId == null ? Optional.empty() : shipments.findByOrderId(orderId);
	}

	/** The label of a shipment, while it is kept; 404 when there is no shipment (not shipped yet). */
	public ShippingLabel label(Shipment s) {
		if (s == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Not shipped yet: no label");
		}
		return Optional.ofNullable(s.getLabelId())
			.flatMap(labels::findById)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "The label is no longer kept"));
	}

	/** The commercial invoice of a parcel that crosses a border, kept as long as its label (D-97); 404 otherwise. */
	public byte[] commercialInvoice(Shipment s) {
		if (s == null) {
			throw new AppException(ErrorCode.NOT_FOUND, "Not shipped yet: no commercial invoice");
		}
		if (!s.isInternational()) {
			throw new AppException(ErrorCode.NOT_FOUND, "The parcel does not cross a border: no commercial invoice");
		}
		return Optional.ofNullable(s.getLabelId())
			.flatMap(labels::findById)
			.map(ShippingLabel::getCommercialInvoice)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "No commercial invoice is kept for this parcel"));
	}

	/** Every shipment, newest first (admin); each filter is optional. */
	public Page<Shipment> page(ShipmentStatus status, String trackingNumber, Pageable pageable) {
		Criteria c = new Criteria();
		if (status != null) {
			c = c.and("status").is(status);
		}
		if (trackingNumber != null && !trackingNumber.isBlank()) {
			c = c.and("trackingNumber").is(trackingNumber.trim());
		}
		Query q = Query.query(c);
		Query count = Query.of(q).limit(0).skip(0);
		return PageableExecutionUtils.getPage(mongo.find(q.with(pageable), Shipment.class), pageable,
				() -> mongo.count(count, Shipment.class));
	}

	private static AppException unavailable(String action, String id, RuntimeException ex) {
		log.warn("shipping carrier failed to {} {}: {}", action, id, ex.toString());
		return new AppException(ErrorCode.SHIPPING_UNAVAILABLE);
	}
}
