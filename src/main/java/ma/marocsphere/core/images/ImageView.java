package ma.marocsphere.core.images;

/**
 * An image as the API answers it: the addresses are built from the keys when read. {@code url} is the largest
 * size. {@code sizes} is {@code null} for an image stored before the sizes existed (P5.2).
 */
public record ImageView(String id, String url, boolean cover, Sizes sizes) {

	public record Sizes(Size card, Size page, Size full) {
	}

	public record Size(String url, int width, int height) {
	}
}
