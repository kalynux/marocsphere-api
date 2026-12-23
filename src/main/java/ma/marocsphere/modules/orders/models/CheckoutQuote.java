package ma.marocsphere.modules.orders.models;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * The cart priced for one delivery address (3.13): items and shipping per artisan. Checkout
 * accepts it until {@code expiresAt} if the cart and its prices are still the same; it is used
 * once ({@code usedAt}, {@code checkoutId}). A TTL index removes it a day after it expires.
 */
@Document(Collections.CHECKOUT_QUOTES)
public class CheckoutQuote {

	public record Line(@Field(targetType = FieldType.OBJECT_ID) String productId, int quantity, long unitPrice) {
	}

	public record Group(@Field(targetType = FieldType.OBJECT_ID) String artisanId, List<Line> lines,
			long itemsSubtotal, long shippingFee, String carrier, String service, int estimatedDays,
			boolean international) {
	}

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	private Address address;

	private List<Group> groups;

	private long total;

	private String currency;

	private Instant createdAt;

	private Instant expiresAt;

	private Instant usedAt;

	@Field(targetType = FieldType.OBJECT_ID)
	private String checkoutId;

	public CheckoutQuote() {
	}

	public CheckoutQuote(String clientId, Address address, List<Group> groups, long total, String currency,
			Instant createdAt, Instant expiresAt) {
		this.clientId = clientId;
		this.address = address;
		this.groups = groups;
		this.total = total;
		this.currency = currency;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	public String getId() {
		return id;
	}

	public String getClientId() {
		return clientId;
	}

	public Address getAddress() {
		return address;
	}

	public List<Group> getGroups() {
		return groups;
	}

	public long getTotal() {
		return total;
	}

	public String getCurrency() {
		return currency;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getUsedAt() {
		return usedAt;
	}

	public String getCheckoutId() {
		return checkoutId;
	}
}
