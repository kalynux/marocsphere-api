package ma.marocsphere.core.images;

import org.springframework.data.mongodb.core.mapping.Field;

/**
 * One image of a product or an experience (ADR-001 § 8, § 9). Only storage keys are kept, never an address. The
 * order of the list is the display order.
 *
 * @param key the picture shown when nothing says which size: the largest one
 * @param photo every size and the original (P5.2); {@code null} for an image stored before, which has {@code key} only
 */
public record GalleryImage(@Field(name = "id") String id, String key, boolean cover, Photo photo) {

	static GalleryImage of(String id, boolean cover, Photo photo) {
		return new GalleryImage(id, photo.full().key(), cover, photo);
	}

	public GalleryImage withCover(boolean value) {
		return new GalleryImage(id, key, value, photo);
	}

	public GalleryImage withPhoto(Photo newPhoto) {
		return of(id, cover, newPhoto);
	}
}
