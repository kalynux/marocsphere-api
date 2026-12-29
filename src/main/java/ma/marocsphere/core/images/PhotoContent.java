package ma.marocsphere.core.images;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.zip.InflaterInputStream;

import ma.marocsphere.core.storage.ImageFile;

/**
 * What {@link PhotoResizer} needs of an uploaded file, and nothing else: the libraries never see the rest. A PNG
 * can hold compressed texts of a few KB that become gigabytes once opened, and both libraries would open them.
 *
 * @param pixels a file the image reader takes
 * @param exif the hidden data of a PNG or a WebP, or {@code null}. A JPEG's is read from {@code pixels}
 * @param profile the colour profile of a PNG or a WebP, or {@code null}. The JPEG reader applies its own
 */
record PhotoContent(byte[] pixels, byte[] exif, byte[] profile) {

	/** What draws a PNG. The other parts are texts, dates, a profile, or the next images of an animation. */
	private static final Set<String> PNG_PIXELS = Set.of("IHDR", "PLTE", "tRNS", "IDAT", "IEND");

	private static final int PNG_SIGNATURE = 8;

	private static final int RIFF_HEADER = 12;

	/** The largest profiles in use take about 1 MB. */
	private static final int MAX_PROFILE_BYTES = 4 * 1024 * 1024;

	private static final byte[] EXIF_PREFIX = "Exif\0\0".getBytes(StandardCharsets.US_ASCII);

	static PhotoContent of(ImageFile photo) {
		return switch (photo.type()) {
			case JPEG -> new PhotoContent(photo.bytes(), null, null);
			case PNG -> ofPng(photo.bytes());
			case WEBP -> ofWebp(photo.bytes());
		};
	}

	/** A PNG is a list of parts: length, name, content, checksum. */
	private static PhotoContent ofPng(byte[] file) {
		ByteArrayOutputStream pixels = new ByteArrayOutputStream(file.length);
		pixels.write(file, 0, Math.min(PNG_SIGNATURE, file.length));
		byte[] exif = null;
		byte[] profile = null;
		ByteBuffer in = ByteBuffer.wrap(file);
		int at = PNG_SIGNATURE;
		while (at + 12L <= file.length) {
			int length = in.getInt(at);
			String name = name(file, at + 4);
			int content = at + 8;
			// A file that ends too early keeps its last part as it is: the image reader refuses it.
			boolean whole = length >= 0 && content + length + 4L <= file.length;
			int next = whole ? content + length + 4 : file.length;
			if (PNG_PIXELS.contains(name)) {
				pixels.write(file, at, next - at);
			}
			else if (whole && name.equals("eXIf")) {
				exif = Arrays.copyOfRange(file, content, content + length);
			}
			else if (whole && name.equals("iCCP")) {
				profile = inflatedProfile(file, content, length);
			}
			at = next;
		}
		return new PhotoContent(pixels.toByteArray(), exif, profile);
	}

	/** The profile's name, a zero, the way it is compressed (one exists), then the profile. */
	private static byte[] inflatedProfile(byte[] file, int from, int length) {
		int at = from;
		while (at < from + length && file[at] != 0) {
			at++;
		}
		int start = at + 2;
		if (start >= from + length) {
			return null;
		}
		try (var in = new InflaterInputStream(new ByteArrayInputStream(file, start, from + length - start))) {
			byte[] profile = in.readNBytes(MAX_PROFILE_BYTES + 1);
			return profile.length > MAX_PROFILE_BYTES ? null : profile;
		}
		catch (IOException ex) {
			// A damaged profile does not make the photo unreadable: its colours are taken for the web's.
			return null;
		}
	}

	/** A WebP is a list of parts too: name, length, content, and a byte more when the length is odd. */
	private static PhotoContent ofWebp(byte[] file) {
		byte[] exif = null;
		byte[] profile = null;
		ByteBuffer in = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
		long at = RIFF_HEADER;
		while (at + 8 <= file.length) {
			int start = (int) at + 8;
			long length = Integer.toUnsignedLong(in.getInt((int) at + 4));
			if (start + length > file.length) {
				break;
			}
			String name = name(file, (int) at);
			int end = start + (int) length;
			if (name.equals("EXIF")) {
				exif = Arrays.copyOfRange(file, start, end);
			}
			else if (name.equals("ICCP") && length <= MAX_PROFILE_BYTES) {
				profile = Arrays.copyOfRange(file, start, end);
			}
			at = end + length % 2;
		}
		return new PhotoContent(file, withoutPrefix(exif), profile);
	}

	/** Some programs write the first bytes of a JPEG's hidden data here too. */
	private static byte[] withoutPrefix(byte[] exif) {
		boolean prefixed = exif != null && exif.length >= EXIF_PREFIX.length
				&& Arrays.equals(exif, 0, EXIF_PREFIX.length, EXIF_PREFIX, 0, EXIF_PREFIX.length);
		return prefixed ? Arrays.copyOfRange(exif, EXIF_PREFIX.length, exif.length) : exif;
	}

	private static String name(byte[] file, int at) {
		return new String(file, at, 4, StandardCharsets.ISO_8859_1);
	}
}
