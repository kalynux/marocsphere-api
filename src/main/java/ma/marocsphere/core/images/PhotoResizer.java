package ma.marocsphere.core.images;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.color.CMMException;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_ColorSpace;
import java.awt.color.ICC_Profile;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.List;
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

import com.drew.imaging.ImageProcessingException;
import com.drew.imaging.jpeg.JpegMetadataReader;
import com.drew.lang.ByteArrayReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifReader;
import com.drew.metadata.jpeg.JpegDirectory;
import com.drew.metadata.jpeg.JpegReader;
import com.luciad.imageio.webp.WebPImageReaderSpi;
import com.luciad.imageio.webp.WebPImageWriterSpi;
import com.luciad.imageio.webp.WebPReadParam;
import com.luciad.imageio.webp.WebPWriteParam;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.storage.ImageFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

	private static final Logger log = LoggerFactory.getLogger(PhotoResizer.class);

	/** More than the main camera of a phone gives in a file of 10 MB. */
	static final long MAX_PIXELS = 50_000_000;

	/** The JPEG library keeps a progressive photo whole in memory, outside the heap, whatever the size read. */
	static final long MAX_PROGRESSIVE_PIXELS = 25_000_000;

	/** The most pixels of a photo in memory. */
	private static final double READ_PIXELS = 16_000_000;

	/** A picture is at most this many times higher than its size is wide: WebP stops at 16383 pixels. */
	private static final int MAX_HEIGHT_RATIO = 3;

	private static final float QUALITY = 0.8f;

	/** Rows whose colours are converted together. */
	private static final int ROWS = 64;

	public record Picture(byte[] webp, int width, int height) {
	}

	private record Dimensions(int width, int height) {

		static Dimensions of(BufferedImage image) {
			return new Dimensions(image.getWidth(), image.getHeight());
		}

		Dimensions onItsSide() {
			return new Dimensions(height, width);
		}

		/** Inside {@code size}, never larger than it is. */
		Dimensions within(PhotoSize size) {
			double by = Math.min(1, Math.min((double) size.width() / width, (double) MAX_HEIGHT_RATIO * size.width() / height));
			return new Dimensions((int) Math.max(1, Math.round(width * by)), (int) Math.max(1, Math.round(height * by)));
		}
	}

	/** Every size; the same {@link Picture} for the sizes a small photo cannot fill. */
	public Map<PhotoSize, Picture> resize(ImageFile photo) {
		PhotoContent content = PhotoContent.of(photo);
		Encoding encoding = Encoding.of(photo.type(), content);
		BufferedImage pixels = read(photo.type(), content.pixels(), encoding);
		Dimensions read = Dimensions.of(pixels);
		// Made smaller before it is turned: fewer pixels to turn.
		Dimensions full = encoding.sideways() ? read.onItsSide().within(PhotoSize.FULL).onItsSide() : read.within(PhotoSize.FULL);
		pixels = upright(scale(pixels, full), encoding.orientation());
		if (content.profile() != null) {
			intoWebColours(pixels, content.profile());
		}

		Map<PhotoSize, Picture> pictures = new EnumMap<>(PhotoSize.class);
		Picture picture = write(pixels);
		pictures.put(PhotoSize.FULL, picture);
		for (PhotoSize size : new PhotoSize[] { PhotoSize.PAGE, PhotoSize.CARD }) {
			Dimensions to = Dimensions.of(pixels).within(size);
			if (!to.equals(Dimensions.of(pixels))) {
				pixels = scale(pixels, to);
				picture = write(pixels);
			}
			pictures.put(size, picture);
		}
		return pictures;
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	/** How the file holds the pixels. {@code orientation}: 1 to 8, as EXIF counts. */
	private record Encoding(int orientation, boolean progressive) {

		/** The picture is a quarter of a turn away from its pixels: its width is their height. */
		boolean sideways() {
			return orientation >= 5;
		}

		static Encoding of(ImageFile.Type type, PhotoContent content) {
			try {
				Metadata data = new Metadata();
				if (type == ImageFile.Type.JPEG) {
					data = JpegMetadataReader.readMetadata(new ByteArrayInputStream(content.pixels()),
							List.of(new ExifReader(), new JpegReader()));
				}
				else if (content.exif() != null) {
					new ExifReader().extract(new ByteArrayReader(content.exif()), data);
				}
				ExifIFD0Directory exif = data.getFirstDirectoryOfType(ExifIFD0Directory.class);
				Integer turned = exif == null ? null : exif.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
				JpegDirectory jpeg = data.getFirstDirectoryOfType(JpegDirectory.class);
				Integer kind = jpeg == null ? null : jpeg.getInteger(JpegDirectory.TAG_COMPRESSION_TYPE);
				return new Encoding(turned == null || turned < 1 || turned > 8 ? 1 : turned, kind != null && kind > 1);
			}
			catch (ImageProcessingException | IOException | RuntimeException ex) {
				// Damaged hidden data does not make a photo unreadable: its pixels are read on their own.
				return new Encoding(1, type == ImageFile.Type.JPEG);
			}
		}
	}

	private static BufferedImage read(ImageFile.Type type, byte[] file, Encoding encoding) {
		ImageReader reader = reader(type);
		// The JPEG reader only warns about missing or damaged pixels, and paints them grey. A file that lacks only its
		// end mark has them all.
		AtomicBoolean damaged = new AtomicBoolean();
		reader.addIIOReadWarningListener((source, warning) -> {
			if (warning != null && (warning.contains("premature end of data segment") || warning.contains("bad Huffman code"))) {
				damaged.set(true);
			}
		});
		try (var in = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
			reader.setInput(in);
			int width = reader.getWidth(0);
			int height = reader.getHeight(0);
			long most = encoding.progressive() ? MAX_PROGRESSIVE_PIXELS : MAX_PIXELS;
			if ((long) width * height > most) {
				throw new AppException(ErrorCode.UPLOAD_IMAGE_TOO_MANY_PIXELS,
						ErrorCode.UPLOAD_IMAGE_TOO_MANY_PIXELS.defaultMessage(),
						Map.of("width", width, "height", height, "maxMegapixels", most / 1_000_000));
			}
			BufferedImage pixels = reader.read(0, reduced(reader, width, height));
			if (damaged.get()) {
				throw unreadable();
			}
			return type == ImageFile.Type.PNG ? plainGrey(pixels) : pixels;
		}
		catch (AppException ex) {
			throw ex;
		}
		catch (IOException | RuntimeException ex) {
			// The readers answer a damaged file with any exception, not only an IOException.
			log.warn("An uploaded photo could not be read", ex);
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

	/** By halves first: in one step, most of the pixels would not count and the picture would look rough. */
	private static BufferedImage scale(BufferedImage from, Dimensions to) {
		BufferedImage image = from;
		while (image.getWidth() >= 2 * to.width() && image.getHeight() >= 2 * to.height()) {
			image = draw(image, image.getWidth() / 2, image.getHeight() / 2, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		}
		return draw(image, to.width(), to.height(), RenderingHints.VALUE_INTERPOLATION_BICUBIC);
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

	/**
	 * Java takes the greys of a PNG with transparency, or of 16 bits, for light and not for the greys of a screen, and
	 * would draw them lighter.
	 */
	private static BufferedImage plainGrey(BufferedImage image) {
		if (!(image.getColorModel() instanceof ComponentColorModel model) || image.getType() == BufferedImage.TYPE_BYTE_GRAY
				|| model.getColorSpace().getType() != ColorSpace.TYPE_GRAY) {
			return image;
		}
		Raster from = image.getRaster();
		int bands = from.getNumBands();
		int shift = model.getComponentSize(0) - 8;
		int width = image.getWidth();
		BufferedImage to = blank(image, width, image.getHeight());
		int[] samples = null;
		int[] row = new int[width];
		for (int y = 0; y < image.getHeight(); y++) {
			samples = from.getPixels(0, y, width, 1, samples);
			for (int x = 0; x < width; x++) {
				int grey = samples[x * bands] >> shift;
				int alpha = model.hasAlpha() ? samples[x * bands + 1] >> shift : 0xFF;
				row[x] = alpha << 24 | grey << 16 | grey << 8 | grey;
			}
			to.setRGB(0, y, width, 1, row, 0, width);
		}
		return to;
	}

	/** The readers of PNG and WebP leave the colours as the file has them. A few rows at a time, for the memory. */
	private static void intoWebColours(BufferedImage image, byte[] profile) {
		try {
			ICC_Profile colours = ICC_Profile.getInstance(profile);
			if (colours.getColorSpaceType() != ColorSpace.TYPE_RGB) {
				return;
			}
			var model = new ComponentColorModel(new ICC_ColorSpace(colours), false, false, ComponentColorModel.OPAQUE,
					DataBuffer.TYPE_BYTE);
			ColorConvertOp convert = new ColorConvertOp(null);
			int width = image.getWidth();
			for (int y = 0; y < image.getHeight(); y += ROWS) {
				int rows = Math.min(ROWS, image.getHeight() - y);
				int[] argb = image.getRGB(0, y, width, rows, null, 0, width);
				byte[] samples = new byte[argb.length * 3];
				for (int i = 0; i < argb.length; i++) {
					samples[i * 3] = (byte) (argb[i] >> 16);
					samples[i * 3 + 1] = (byte) (argb[i] >> 8);
					samples[i * 3 + 2] = (byte) argb[i];
				}
				WritableRaster raster = model.createCompatibleWritableRaster(width, rows);
				raster.setDataElements(0, 0, width, rows, samples);
				BufferedImage web = convert.filter(new BufferedImage(model, raster, false, null),
						new BufferedImage(width, rows, BufferedImage.TYPE_INT_RGB));
				int[] rgb = web.getRGB(0, 0, width, rows, null, 0, width);
				for (int i = 0; i < rgb.length; i++) {
					rgb[i] = argb[i] & 0xFF000000 | rgb[i] & 0xFFFFFF;
				}
				image.setRGB(0, y, width, rows, rgb, 0, width);
			}
		}
		catch (IllegalArgumentException | CMMException ex) {
			// A damaged profile: the colours are taken for the web's, as a browser does.
			log.warn("The colour profile of an uploaded photo could not be used", ex);
		}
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
