package ma.marocsphere.core.images;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.awt.Color;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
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
		for (byte[] photo : List.of(jpeg, Pictures.progressiveJpeg(1200, 900))) {
			byte[] cutAndClosed = Arrays.copyOf(photo, photo.length / 2);
			cutAndClosed[cutAndClosed.length - 2] = (byte) 0xFF;
			cutAndClosed[cutAndClosed.length - 1] = (byte) 0xD9;
			assertRefused(cutAndClosed, ErrorCode.UPLOAD_IMAGE_UNREADABLE);
		}
	}

	@Test
	void aPhotoThatLacksOnlyItsEndMarkIsTaken() {
		byte[] jpeg = Pictures.jpeg(1200, 900);
		assertSize(resize(Arrays.copyOf(jpeg, jpeg.length - 2)).get(PhotoSize.CARD), 480, 360);
	}

	private void assertGrey(byte[] photo, int grey) {
		int rgb = Pictures.readWebp(resize(photo).get(PhotoSize.CARD).webp()).getRGB(20, 20);
		assertThat(rgb >> 16 & 0xFF).isCloseTo(grey, within(3));
		assertThat(rgb >> 8 & 0xFF).isCloseTo(grey, within(3));
		assertThat(rgb & 0xFF).isCloseTo(grey, within(3));
	}

	/** In a profile that counts light, the middle grey is 188 on a screen. */
	@Test
	void coloursBecomeThoseOfTheWeb() {
		byte[] light = ICC_Profile.getInstance(ColorSpace.CS_LINEAR_RGB).getData();
		Color middle = new Color(128, 128, 128);
		byte[] png = Pictures.png(Pictures.plain(BufferedImage.TYPE_INT_RGB, 100, middle));
		assertGrey(png, 128);
		assertGrey(Pictures.withPart(png, "iCCP", Pictures.compressedPart(light)), 188);
		assertGrey(Pictures.webpWithProfile(100, middle, light), 188);
		// A profile that cannot be used changes nothing.
		assertGrey(Pictures.withPart(png, "iCCP", Pictures.compressedPart(new byte[500])), 128);
	}

	@Test
	void theGreysOfAPngStayTheSame() {
		assertGrey(Pictures.png(Pictures.plain(BufferedImage.TYPE_BYTE_GRAY, 100, Color.BLACK)), 0);
		for (int type : new int[] { BufferedImage.TYPE_BYTE_GRAY, BufferedImage.TYPE_USHORT_GRAY }) {
			BufferedImage image = new BufferedImage(100, 100, type);
			fill(image.getRaster(), type == BufferedImage.TYPE_BYTE_GRAY ? new int[] { 128 } : new int[] { 128 << 8 });
			assertGrey(Pictures.png(image), 128);
		}
		var greyAndAlpha = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY), true, false,
				Transparency.TRANSLUCENT, DataBuffer.TYPE_BYTE);
		WritableRaster raster = greyAndAlpha.createCompatibleWritableRaster(100, 100);
		fill(raster, new int[] { 128, 255 });
		assertGrey(Pictures.png(new BufferedImage(greyAndAlpha, raster, false, null)), 128);
	}

	private static void fill(WritableRaster raster, int[] pixel) {
		for (int y = 0; y < raster.getHeight(); y++) {
			for (int x = 0; x < raster.getWidth(); x++) {
				raster.setPixel(x, y, pixel);
			}
		}
	}

	/** A few KB can become gigabytes once opened: the libraries never see these parts. */
	@Test
	void theTextsAndTheEndlessProfileOfAPngAreNeverOpened() {
		byte[] png = Pictures.png(100, 100);
		byte[] zeros = Pictures.compressedPart(new byte[20_000_000]);
		assertThat(zeros.length).isLessThan(50_000);
		byte[] trap = png;
		for (String name : List.of("zTXt", "iTXt", "iCCP")) {
			trap = Pictures.withPart(trap, name, zeros);
		}
		PhotoContent content = PhotoContent.of(new ImageFile(trap, ImageFile.Type.PNG));
		assertThat(content.pixels()).hasSizeLessThanOrEqualTo(png.length);
		assertThat(new String(content.pixels(), StandardCharsets.ISO_8859_1)).doesNotContain("zTXt", "iTXt", "iCCP");
		assertThat(content.profile()).isNull();
		assertSize(resize(trap).get(PhotoSize.CARD), 100, 100);
	}

	@Test
	void aPngOrAWebpIsTurnedToo() {
		byte[] jpeg = Pictures.phoneJpeg(800, 600, 6);
		// After the JPEG's own start, the name and the length of the part, and "Exif": the hidden data itself.
		int length = ((jpeg[4] & 0xFF) << 8 | jpeg[5] & 0xFF) - 8;
		byte[] exif = Arrays.copyOfRange(jpeg, 12, 12 + length);
		assertSize(resize(Pictures.withPart(Pictures.png(800, 600), "eXIf", exif)).get(PhotoSize.FULL), 600, 800);
		byte[] webp = Pictures.webp(800, 600);
		ByteBuffer turned = ByteBuffer.allocate(webp.length + 8 + exif.length + exif.length % 2).order(ByteOrder.LITTLE_ENDIAN);
		turned.put(webp).put("EXIF".getBytes(StandardCharsets.US_ASCII)).putInt(exif.length).put(exif);
		turned.putInt(4, turned.capacity() - 8);
		assertSize(resize(turned.array()).get(PhotoSize.FULL), 600, 800);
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
