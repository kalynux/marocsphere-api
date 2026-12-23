package ma.marocsphere.modules.cart.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A client's cart (3.11, ADR-002 D-4, D-22): one per client, products from several artisans.
 * Prices are not stored: they are read live, so a price change is never hidden. Created by the
 * first item, kept when emptied.
 */
@Document(Collections.CARTS)
public class Cart {

	@Id
	private String id;

	/** Two tabs changing the cart at once: the second save retries on the fresh copy. */
	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	private List<CartLine> lines = new ArrayList<>();

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Cart() {
	}

	public Cart(String clientId) {
		this.clientId = clientId;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getClientId() {
		return clientId;
	}

	public List<CartLine> getLines() {
		return lines;
	}

	public void setLines(List<CartLine> lines) {
		this.lines = new ArrayList<>(lines);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
