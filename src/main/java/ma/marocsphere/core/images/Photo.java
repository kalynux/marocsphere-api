package ma.marocsphere.core.images;

import java.util.List;
import java.util.stream.Stream;

/**
 * The stored files of one uploaded photo (P5.2, D-102): the pictures the apps show, and the file as it was sent.
 * Embedded in the document that owns the photo; written only by {@link Photos}.
 *
 * @param original the key of the file as it was sent. It can hold the place where the photo was taken: never put
 *     it, or an address made from it, in an answer, a mail or an event
 */
public record Photo(String original, Shown card, Shown page, Shown full) {

	/** One picture. Two sizes of a small photo can be the same file. */
	public record Shown(String key, int width, int height) {
	}

	/** Every file, each once. */
	List<String> keys() {
		return Stream.of(original, card.key(), page.key(), full.key()).distinct().toList();
	}
}
