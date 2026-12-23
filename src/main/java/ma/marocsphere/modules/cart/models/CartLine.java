package ma.marocsphere.modules.cart.models;

import java.time.Instant;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One product in the cart. {@code artisanId} is copied from the product when it is added, so the
 * cart groups per artisan without reading every product (ADR-002 D-4).
 */
public record CartLine(
		@Field(targetType = FieldType.OBJECT_ID) String productId,
		@Field(targetType = FieldType.OBJECT_ID) String artisanId,
		int quantity,
		Instant addedAt) {

	public CartLine withQuantity(int newQuantity) {
		return new CartLine(productId, artisanId, newQuantity, addedAt);
	}
}
