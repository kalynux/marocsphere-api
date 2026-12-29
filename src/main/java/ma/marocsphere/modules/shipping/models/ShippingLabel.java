package ma.marocsphere.modules.shipping.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A shipment's papers, as the carrier made them: the label (3.13) and, for a parcel that crosses a border,
 * the commercial invoice (D-97). Kept here rather than in the public image
 * storage: they carry the client's name, address and phone. Deleted by a TTL index at
 * {@code expiresAt}, {@value #KEEP_DAYS} days after they were made.
 */
@Document(Collections.SHIPPING_LABELS)
public class ShippingLabel {

	public static final int KEEP_DAYS = 90;

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String shipmentId;

	private String contentType;

	private byte[] content;

	/** A PDF; null for a parcel that stays in Morocco. */
	private byte[] commercialInvoice;

	private Instant createdAt;

	private Instant expiresAt;

	public ShippingLabel() {
	}

	public ShippingLabel(String shipmentId, String contentType, byte[] content, byte[] commercialInvoice, Instant createdAt,
			Instant expiresAt) {
		this.shipmentId = shipmentId;
		this.contentType = contentType;
		this.content = content;
		this.commercialInvoice = commercialInvoice;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	public String getId() {
		return id;
	}

	public String getShipmentId() {
		return shipmentId;
	}

	public String getContentType() {
		return contentType;
	}

	public byte[] getContent() {
		return content;
	}

	public byte[] getCommercialInvoice() {
		return commercialInvoice;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}
}
