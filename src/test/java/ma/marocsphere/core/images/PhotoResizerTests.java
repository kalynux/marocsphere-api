package ma.marocsphere.core.images;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.images.PhotoResizer.Picture;
import ma.marocsphere.core.storage.ImageFile;
import ma.marocsphere.support.Pictures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** A photo made into three WebP pictures (P5.2, D-102), with real pictures. */
class PhotoResizerTests {

	private final PhotoResizer resizer = new PhotoResizer();

	private Map<PhotoSize, Picture> resize(byte[] photo) {
		return resizer.resize(new ImageFile(photo, ImageFile.sniff(photo).orElseThrow()));
	}

	private void assertRefused(byte[] photo, ErrorCode code) {
		assertThatThrownBy(() -> resize(photo)).isInstanceOfSatisfying(AppException.class,
				ex -> assertThat(ex.code()).isEqualTo(code));
	}

	private static void assertSize(Picture picture, int width, int height) {
		assertThat(ImageFile.sniff(picture.webp())).contains(ImageFile.Type.WEBP);
		BufferedImage shown = Pictures.readWebp(picture.webp());
		assertThat(new int[] { shown.getWidth(), shown.getHeight() }).containsExactly(width, height);
		assertThat(new int[] { picture.width(), picture.height() }).containsExactly(width, height);
	}

	/** Red or blue, whatever the compression changed a little. */
	private static String colour(BufferedImage image, double x, double y) {
		int rgb = image.getRGB((int) (image.getWidth() * x), (int) (image.getHeight() * y));
		int red = rgb >> 16 & 0xFF;
		int blue = rgb & 0xFF;
		return red > 200 && blue < 60 ? "red" : blue > 200 && red < 60 ? "blue" : Integer.toHexString(rgb);
	}

	@Test
	void aPhotoBecomesThreeSizes() {
		Map<PhotoSize, Picture> sizes = resize(Pictures.jpeg(2400, 1800));
		assertSize(sizes.get(PhotoSize.CARD), 480, 360);
		assertSize(sizes.get(PhotoSize.PAGE), 960, 720);
		assertSize(sizes.get(PhotoSize.FULL), 1600, 1200);
		BufferedImage card = Pictures.readWebp(sizes.get(PhotoSize.CARD).webp());
		assertThat(colour(card, .25, .25)).isEqualTo("red");
		assertThat(colour(card, .75, .25)).isEqualTo("blue");
		assertThat(colour(card, .25, .75)).isEqualTo("blue");
	}

	@Test
	void everyAcceptedTypeWorks() {
		for (byte[] photo : List.of(Pictures.png(1000, 500), Pictures.webp(1000, 500), Pictures.progressiveJpeg(1000, 500))) {
			Map<PhotoSize, Picture> sizes = resize(photo);
			assertSize(sizes.get(PhotoSize.CARD), 480, 240);
			assertThat(colour(Pictures.readWebp(sizes.get(PhotoSize.CARD).webp()), .25, .25)).isEqualTo("red");
		}
	}

	@Test
	void aSmallPhotoIsNeverEnlarged() {
		Map<PhotoSize, Picture> sizes = resize(Pictures.png(600, 300));
		assertSize(sizes.get(PhotoSize.CARD), 480, 240);
		assertSize(sizes.get(PhotoSize.PAGE), 600, 300);
		assertThat(sizes.get(PhotoSize.FULL)).isSameAs(sizes.get(PhotoSize.PAGE));

		Map<PhotoSize, Picture> tiny = resize(Pictures.png(1, 1));
		assertSize(tiny.get(PhotoSize.CARD), 1, 1);
		assertThat(tiny.get(PhotoSize.FULL)).isSameAs(tiny.get(PhotoSize.CARD));
	}

	@Test
	void aVeryLongPhotoStaysInsideTheLimits() {
		assertSize(resize(Pictures.png(100, 20_000)).get(PhotoSize.FULL), 24, 4800);
		assertSize(resize(Pictures.png(20_000, 100)).get(PhotoSize.FULL), 1600, 8);
	}

	/** Where the red quarter is once the photo is the right way up, for each way a phone can be held. */
	@ParameterizedTest
	@CsvSource({ "1, 800, 600, .25, .25", "2, 800, 600, .75, .25", "3, 800, 600, .75, .75", "4, 800, 600, .25, .75",
			"5, 600, 800, .25, .25", "6, 600, 800, .75, .25", "7, 600, 800, .75, .75", "8, 600, 800, .25, .75" })
	void aPhotoIsShownTheRightWayUp(int orientation, int width, int height, double x, double y) {
		Picture full = resize(Pictures.phoneJpeg(800, 600, orientation)).get(PhotoSize.FULL);
		assertSize(full, width, height);
		BufferedImage shown = Pictures.readWebp(full.webp());
		assertThat(colour(shown, x, y)).isEqualTo("red");
		assertThat(colour(shown, 1 - x, y)).isEqualTo("blue");
		assertThat(colour(shown, x, 1 - y)).isEqualTo("blue");
	}

	@Test
	void nothingHiddenIsLeft() {
		byte[] photo = Pictures.phoneJpeg(800, 600, 6);
		assertThat(new String(photo, StandardCharsets.ISO_8859_1)).contains(Pictures.CAMERA, "Exif");
		resize(photo).values().forEach(p -> assertThat(new String(p.webp(), StandardCharsets.ISO_8859_1))
			.doesNotContain(Pictures.CAMERA, "Exif", "EXIF", "XMP "));
	}

	@Test
	void aTransparentPictureStaysTransparent() {
		BufferedImage card = Pictures.readWebp(resize(Pictures.transparentPng(1000, 1000)).get(PhotoSize.CARD).webp());
		assertThat(card.getRGB(400, 400) >>> 24).isZero();
		assertThat(card.getRGB(100, 100) >>> 24).isEqualTo(255);
		assertThat(colour(card, .2, .2)).isEqualTo("red");
	}

	@Test
	void aDamagedPhotoIsRefused() {
		assertRefused(Arrays.copyOf(Pictures.png(100, 100), 40), ErrorCode.UPLOAD_IMAGE_UNREADABLE);
		byte[] rubbish = Pictures.webp(100, 100);
		Arrays.fill(rubbish, 16, rubbish.length, (byte) 7);
		assertRefused(rubbish, ErrorCode.UPLOAD_IMAGE_UNREADABLE);
		byte[] jpeg = Pictures.jpeg(1200, 900);
		assertRefused(Arrays.copyOf(jpeg, jpeg.length / 2), ErrorCode.UPLOAD_IMAGE_UNREADABLE);
	}

	@Test
	void tooManyPixelsAreRefusedBeforeTheyAreRead() {
		// The width and the height a PNG announces are at 16 and 20: a small file can announce anything.
		byte[] huge = Pictures.png(100, 100);
		ByteBuffer.wrap(huge).putInt(16, 10_000).putInt(20, 10_000);
		CRC32 crc = new CRC32();
		crc.update(huge, 12, 17);
		ByteBuffer.wrap(huge).putInt(29, (int) crc.getValue());
		assertRefused(huge, ErrorCode.UPLOAD_IMAGE_TOO_MANY_PIXELS);

		assertRefused(Pictures.progressiveJpeg(5100, 5000), ErrorCode.UPLOAD_IMAGE_TOO_MANY_PIXELS);
		assertSize(resize(Pictures.jpeg(5100, 5000)).get(PhotoSize.CARD), 480, 471);
	}
}
