package ma.marocsphere.support;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import com.luciad.imageio.webp.WebPImageReaderSpi;
import com.luciad.imageio.webp.WebPImageWriterSpi;

/** Real pictures for the tests: red in the top left quarter, blue everywhere else. */
public final class Pictures {

	/** A text a camera could write in a photo, next to where it was taken. */
	public static final String CAMERA = "Marocsphere Test Camera";

	private Pictures() {
	}

	public static byte[] png(int width, int height) {
		return write(draw(width, height), "png");
	}

	/** See-through where the others are blue. */
	public static byte[] transparentPng(int width, int height) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(0, 0, width / 2, height / 2);
		g.dispose();
		return write(image, "png");
	}

	public static byte[] jpeg(int width, int height) {
		return write(draw(width, height), "jpg");
	}

	public static byte[] progressiveJpeg(int width, int height) {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
		ImageWriteParam param = writer.getDefaultWriteParam();
		param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
		return write(writer, param, draw(width, height));
	}

	public static byte[] webp(int width, int height) {
		ImageWriter writer = new WebPImageWriterSpi().createWriterInstance(null);
		return write(writer, writer.getDefaultWriteParam(), draw(width, height));
	}

	/**
	 * A JPEG as a phone writes it: the pixels as the sensor saw them, and in the hidden data how to turn
	 * them (1 to 8), the camera and a GPS position.
	 */
	public static byte[] phoneJpeg(int width, int height, int orientation) {
		byte[] camera = (CAMERA + "\0").getBytes(StandardCharsets.US_ASCII);
		int entries = 3;
		int cameraAt = 8 + 2 + entries * 12 + 4;
		int gpsAt = cameraAt + camera.length;
		ByteBuffer tiff = ByteBuffer.allocate(gpsAt + 2 + 12 + 4);
		tiff.put(new byte[] { 'M', 'M', 0, 42 }).putInt(8);
		tiff.putShort((short) entries);
		tiff.putShort((short) 0x0110).putShort((short) 2).putInt(camera.length).putInt(cameraAt);
		tiff.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
		tiff.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(gpsAt);
		tiff.putInt(0).put(camera);
		tiff.putShort((short) 1);
		tiff.putShort((short) 1).putShort((short) 2).putInt(2).put(new byte[] { 'N', 0, 0, 0 });
		tiff.putInt(0);
		byte[] jpeg = jpeg(width, height);
		int length = 2 + 6 + tiff.capacity();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(jpeg, 0, 2);
		out.writeBytes(new byte[] { (byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length, 'E', 'x', 'i', 'f', 0, 0 });
		out.writeBytes(tiff.array());
		out.write(jpeg, 2, jpeg.length - 2);
		return out.toByteArray();
	}

	/** Reads a WebP back. */
	public static BufferedImage readWebp(byte[] bytes) {
		try {
			ImageReader reader = new WebPImageReaderSpi().createReaderInstance(null);
			reader.setInput(new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes)));
			return reader.read(0);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static BufferedImage draw(int width, int height) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.BLUE);
		g.fillRect(0, 0, width, height);
		g.setColor(Color.RED);
		g.fillRect(0, 0, width / 2, height / 2);
		g.dispose();
		return image;
	}

	private static byte[] write(BufferedImage image, String format) {
		ImageWriter writer = ImageIO.getImageWritersByFormatName(format).next();
		return write(writer, writer.getDefaultWriteParam(), image);
	}

	private static byte[] write(ImageWriter writer, ImageWriteParam param, BufferedImage image) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (var stream = new MemoryCacheImageOutputStream(out)) {
			writer.setOutput(stream);
			writer.write(null, new IIOImage(image, null, null), param);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		finally {
			writer.dispose();
		}
		return out.toByteArray();
	}
}
