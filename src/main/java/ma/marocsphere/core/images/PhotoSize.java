package ma.marocsphere.core.images;

/** The sizes every uploaded photo is shown in (P5.2, D-102), by the most pixels of its width. */
public enum PhotoSize {

	/** A card in a list. */
	CARD(480),
	/** The width of a page on a phone, half of it on a computer. */
	PAGE(960),
	/** The photo alone on the screen. */
	FULL(1600);

	private final int width;

	PhotoSize(int width) {
		this.width = width;
	}

	public int width() {
		return width;
	}
}
