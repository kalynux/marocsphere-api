package ma.marocsphere.core.images;

/** An image as the API answers it: the URL is built from the key when read. */
public record ImageView(String id, String url, boolean cover) {
}
