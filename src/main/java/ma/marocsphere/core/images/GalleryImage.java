package ma.marocsphere.core.images;

import org.springframework.data.mongodb.core.mapping.Field;

/**
 * One image of a product or an experience (ADR-001 § 8, § 9). Only the storage key is kept,
 * never the URL. The order of the list is the display order.
 */
public record GalleryImage(@Field(name = "id") String id, String key, boolean cover) {

	public GalleryImage withCover(boolean value) {
		return new GalleryImage(id, key, value);
	}

	public GalleryImage withKey(String newKey) {
		return new GalleryImage(id, newKey, cover);
	}
}
