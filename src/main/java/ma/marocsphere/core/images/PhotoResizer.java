package ma.marocsphere.core.images;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.jpeg.JpegDirectory;
import com.luciad.imageio.webp.WebPImageReaderSpi;
import com.luciad.imageio.webp.WebPImageWriterSpi;
import com.luciad.imageio.webp.WebPReadParam;
import com.luciad.imageio.webp.WebPWriteParam;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.ImageFile;
import org.springframework.stereotype.Component;

/**
 * Makes a photo into the WebP pictures the apps show, one per {@link PhotoSize} (P5.2, D-102): the right way
 * up, in the colours of the web, never enlarged, and without what the camera wrote in the file (the place,
 * the device).
 *
 * <p>Pixels take far more memory than the file: a large photo is read at a reduced size, and one that
 * announces too many pixels is refused before it is read.
 */
@Component
public class PhotoResizer {

	/** More than the main camera of a phone gives in a file of 10 MB. */
	static final long MAX_PIXELS = 50_000_000;

	/** The JPEG library keeps a progressive photo whole in memory, outside the heap, whatever the size read. */
	static final long MAX_PROGRESSIVE_PIXELS = 25_000_000;

	/** The most pixels of a photo in memory. */
	private static final double READ_PIXELS = 16_000_000;

	/** A picture is at most this many times higher than its size is wide: WebP stops at 16383 pixels. */
	private static final int MAX_HEIGHT_RATIO = 3;

	private static final float QUALITY = 0.8f;

	public record Picture(byte[] webp, int width, int height) {
	}

	/** Every size; the same {@link Picture} for the sizes a small photo cannot fill. */
	public Map<PhotoSize, Picture> resize(ImageFile photo) {
		Hidden hidden = Hidden.of(photo);
		BufferedImage pixels = read(photo, hidden);
		boolean sideways = hidden.orientation() >= 5;
		int[] full = fit(sideways ? pixels.getHeight() : pixels.getWidth(),
				sideways ? pixels.getWidth() : pixels.getHeight(), PhotoSize.FULL);
		pixels = upright(scale(pixels, sideways ? full[1] : full[0], sideways ? full[0] : full[1]), hidden.orientation());

		Map<PhotoSize, Picture> pictures = new EnumMap<>(PhotoSize.class);
		Picture picture = write(pixels);
		pictures.put(PhotoSize.FULL, picture);
		for (PhotoSize size : new PhotoSize[] { PhotoSize.PAGE, PhotoSize.CARD }) {
			int[] to = fit(pixels.getWidth(), pixels.getHeight(), size);
			if (to[0] != pixels.getWidth() || to[1] != pixels.getHeight()) {
				pixels = scale(pixels, to[0], to[1]);
				picture = write(pixels);
			}
			pictures.put(size, picture);
		}
		return pictures;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	/** What the file says of the photo besides its pixels. {@code orientation}: 1 to 8, as EXIF counts. */
	private record Hidden(int orientation, boolean progressive) {

		static Hidden of(ImageFile photo) {
			try {
				Metadata data = ImageMetadataReader.readMetadata(new ByteArrayInputStream(photo.bytes()), photo.bytes().length);
				ExifIFD0Directory exif = data.getFirstDirectoryOfType(ExifIFD0Directory.class);
				Integer turned = exif == null ? null : exif.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
				JpegDirectory jpeg = data.getFirstDirectoryOfType(JpegDirectory.class);
				Integer kind = jpeg == null ? null : jpeg.getInteger(JpegDirectory.TAG_COMPRESSION_TYPE);
				return new Hidden(turned == null || turned < 1 || turned > 8 ? 1 : turned, kind != null && kind > 1);
			}
			catch (ImageProcessingException | IOException | RuntimeException ex) {
				// Damaged hidden data does not make a photo unreadable: its pixels are read on their own.
				return new Hidden(1, photo.type() == ImageFile.Type.JPEG);
			}
		}
	}

	private static BufferedImage read(ImageFile photo, Hidden hidden) {
		ImageReader reader = reader(photo.type());
		// The JPEG reader only warns about a file that ends too early, and paints the rest grey.
		AtomicBoolean endsEarly = new AtomicBoolean();
		reader.addIIOReadWarningListener((source, warning) -> {
			if (warning != null && (warning.contains("Premature end") || warning.contains("Truncated"))) {
				endsEarly.set(true);
			}
		});
		try (var in = new MemoryCacheImageInputStream(new ByteArrayInputStream(photo.bytes()))) {
			reader.setInput(in);
			int width = reader.getWidth(0);
			int height = reader.getHeight(0);
			long most = hidden.progressive() ? MAX_PROGRESSIVE_PIXELS : MAX_PIXELS;
			if ((long) width * height > most) {
				throw new AppException(ErrorCode.UPLOAD_IMAGE_TOO_MANY_PIXELS,
						ErrorCode.UPLOAD_IMAGE_TOO_MANY_PIXELS.defaultMessage(),
						Map.of("width", width, "height", height, "maxMegapixels", most / 1_000_000));
			}
			BufferedImage pixels = reader.read(0, reduced(reader, width, height));
			if (endsEarly.get()) {
				throw unreadable();
			}
			return pixels;
		}
		catch (AppException ex) {
			throw ex;
		}
		catch (IOException | RuntimeException ex) {
			// The readers answer a damaged file with any exception, not only an IOException.
			throw unreadable();
		}
		finally {
			reader.dispose();
		}
	}

	private static ImageReadParam reduced(ImageReader reader, int width, int height) {
		int step = (int) Math.max(1, Math.ceil(Math.sqrt((double) width * height / READ_PIXELS)));
		ImageReadParam param = reader.getDefaultReadParam();
		if (param instanceof WebPReadParam webp) {
			webp.setUseScaling(step > 1);
			webp.setScaledWidth(Math.ceilDiv(width, step));
			webp.setScaledHeight(Math.ceilDiv(height, step));
		}
		else {
			param.setSourceSubsampling(step, step, 0, 0);
		}
		return param;
	}

	/** The WebP classes are named, not looked up: ImageIO may not find them inside the application's jar. */
	private static ImageReader reader(ImageFile.Type type) {
		return type == ImageFile.Type.WEBP ? new WebPImageReaderSpi().createReaderInstance(null)
				: ImageIO.getImageReadersByMIMEType(type.contentType()).next();
	}

	private static AppException unreadable() {
		return new AppException(ErrorCode.UPLOAD_IMAGE_UNREADABLE);
	}

	// ── Drawing ──────────────────────────────────────────────────────────────

	private static int[] fit(int width, int height, PhotoSize size) {
		double by = Math.min(1, Math.min((double) size.width() / width, (double) MAX_HEIGHT_RATIO * size.width() / height));
		return new int[] { (int) Math.max(1, Math.round(width * by)), (int) Math.max(1, Math.round(height * by)) };
	}

	/** By halves first: in one step, most of the pixels would not count and the picture would look rough. */
	private static BufferedImage scale(BufferedImage from, int width, int height) {
		BufferedImage image = from;
		while (image.getWidth() >= 2 * width && image.getHeight() >= 2 * height) {
			image = draw(image, image.getWidth() / 2, image.getHeight() / 2, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		}
		return draw(image, width, height, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
	}

	/** Always into sRGB, the colours of the web: a phone's own colours are converted here. */
	private static BufferedImage draw(BufferedImage from, int width, int height, Object how) {
		BufferedImage to = blank(from, width, height);
		Graphics2D g = to.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, how);
		g.drawImage(from, 0, 0, width, height, null);
		g.dispose();
		return to;
	}

	private static BufferedImage upright(BufferedImage image, int orientation) {
		int w = image.getWidth();
		int h = image.getHeight();
		AffineTransform turn = switch (orientation) {
			case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
			case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
			case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
			case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
			case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
			case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
			case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
			default -> null;
		};
		if (turn == null) {
			return image;
		}
		BufferedImage to = orientation >= 5 ? blank(image, h, w) : blank(image, w, h);
		Graphics2D g = to.createGraphics();
		g.drawImage(image, turn, null);
		g.dispose();
		return to;
	}

	private static BufferedImage blank(BufferedImage like, int width, int height) {
		return new BufferedImage(width, height,
				like.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
	}

	private static Picture write(BufferedImage image) {
		ImageWriter writer = new WebPImageWriterSpi().createWriterInstance(null);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (var stream = new MemoryCacheImageOutputStream(out)) {
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionType(param.getCompressionTypes()[WebPWriteParam.LOSSY_COMPRESSION]);
			param.setCompressionQuality(QUALITY);
			writer.setOutput(stream);
			writer.write(null, new IIOImage(image, null, null), param);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		finally {
			writer.dispose();
		}
		return new Picture(out.toByteArray(), image.getWidth(), image.getHeight());
	}
}
