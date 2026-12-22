package ma.marocsphere.modules.catalog.models;

import org.springframework.data.mongodb.core.mapping.Field;

/** An image in R2 (or the local store): only the key is kept. The list order is the display order. */
public record ProductImage(@Field(name = "id") String id, String key, boolean cover) {

	public ProductImage withCover(boolean value) {
		return new ProductImage(id, key, value);
	}

	public ProductImage withKey(String newKey) {
		return new ProductImage(id, newKey, cover);
	}
}
