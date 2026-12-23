package ma.marocsphere.modules.shipping.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A shipment's label, as the carrier made it (3.13). Kept here rather than in the public image
 * storage: it carries the client's name, address and phone. Deleted by a TTL index at
 * {@code expiresAt}, {@value #KEEP_DAYS} days after it was made.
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

	private Instant createdAt;

	private Instant expiresAt;

	public ShippingLabel() {
	}

	public ShippingLabel(String shipmentId, String contentType, byte[] content, Instant createdAt, Instant expiresAt) {
		this.shipmentId = shipmentId;
		this.contentType = contentType;
		this.content = content;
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

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}
}
