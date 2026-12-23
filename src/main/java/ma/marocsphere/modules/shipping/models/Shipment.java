package ma.marocsphere.modules.shipping.models;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.shipping.carriers.ShippingCarrier;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * The parcel of one order (3.13, ADR-002 D-6), one per order. {@code from} and {@code to} keep
 * only the places (country, city, postcode); the full addresses are on the order and the label.
 * {@code events} is the carrier's tracking, refreshed by the tracking job.
 */
@Document(Collections.SHIPMENTS)
public class Shipment {

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String orderId;

	private String orderReference;

	private String carrier;

	private String service;

	private String trackingNumber;

	private ShipmentStatus status = ShipmentStatus.LABEL_CREATED;

	private List<ShippingCarrier.TrackingEvent> events = new ArrayList<>();

	private boolean international;

	private ShippingCarrier.Parcel parcel;

	private ShippingCarrier.Place from;

	private ShippingCarrier.Place to;

	private String pickupReference;

	private LocalDate pickupDate;

	@Field(targetType = FieldType.OBJECT_ID)
	private String labelId;

	private Instant lastPolledAt;

	private Instant deliveredAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Shipment() {
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public Long getVersion() {
		return version;
	}

	public String getOrderId() {
		return orderId;
	}

	public void setOrderId(String orderId) {
		this.orderId = orderId;
	}

	public String getOrderReference() {
		return orderReference;
	}

	public void setOrderReference(String orderReference) {
		this.orderReference = orderReference;
	}

	public String getCarrier() {
		return carrier;
	}

	public void setCarrier(String carrier) {
		this.carrier = carrier;
	}

	public String getService() {
		return service;
	}

	public void setService(String service) {
		this.service = service;
	}

	public String getTrackingNumber() {
		return trackingNumber;
	}

	public void setTrackingNumber(String trackingNumber) {
		this.trackingNumber = trackingNumber;
	}

	public ShipmentStatus getStatus() {
		return status;
	}

	public void setStatus(ShipmentStatus status) {
		this.status = status;
	}

	public List<ShippingCarrier.TrackingEvent> getEvents() {
		return events;
	}

	public void setEvents(List<ShippingCarrier.TrackingEvent> events) {
		this.events = events;
	}

	public boolean isInternational() {
		return international;
	}

	public void setInternational(boolean international) {
		this.international = international;
	}

	public ShippingCarrier.Parcel getParcel() {
		return parcel;
	}

	public void setParcel(ShippingCarrier.Parcel parcel) {
		this.parcel = parcel;
	}

	public ShippingCarrier.Place getFrom() {
		return from;
	}

	public void setFrom(ShippingCarrier.Place from) {
		this.from = from;
	}

	public ShippingCarrier.Place getTo() {
		return to;
	}

	public void setTo(ShippingCarrier.Place to) {
		this.to = to;
	}

	public String getPickupReference() {
		return pickupReference;
	}

	public void setPickupReference(String pickupReference) {
		this.pickupReference = pickupReference;
	}

	public LocalDate getPickupDate() {
		return pickupDate;
	}

	public void setPickupDate(LocalDate pickupDate) {
		this.pickupDate = pickupDate;
	}

	public String getLabelId() {
		return labelId;
	}

	public void setLabelId(String labelId) {
		this.labelId = labelId;
	}

	public Instant getLastPolledAt() {
		return lastPolledAt;
	}

	public void setLastPolledAt(Instant lastPolledAt) {
		this.lastPolledAt = lastPolledAt;
	}

	public Instant getDeliveredAt() {
		return deliveredAt;
	}

	public void setDeliveredAt(Instant deliveredAt) {
		this.deliveredAt = deliveredAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
