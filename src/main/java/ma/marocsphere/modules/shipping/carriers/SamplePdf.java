package ma.marocsphere.modules.shipping.carriers;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The stand-in carrier's papers: lines of text on A4 pages, enough for a browser to open and print.
 * Plain ASCII only: accents are dropped, any other letter becomes {@code ?}. A real carrier sends its own PDF.
 */
final class SamplePdf {

	private static final int PAGE_HEIGHT = 842;

	private static final int MARGIN = 50;

	private SamplePdf() {
	}

	/** A line too long for the page goes on the next one; lines too many go on the next page. */
	static byte[] of(List<String> lines, int fontSize) {
		int leading = fontSize * 3 / 2;
		// Capitals are the widest letters of Helvetica: about 0.7 of their height on average.
		int perLine = (595 - 2 * MARGIN) * 10 / (7 * fontSize);
		int perPage = (PAGE_HEIGHT - 2 * MARGIN) / leading;
		List<String> wrapped = new ArrayList<>();
		lines.forEach(l -> wrap(ascii(l), perLine, wrapped));

		int pages = Math.max(1, (wrapped.size() + perPage - 1) / perPage);
		List<String> objects = new ArrayList<>();
		StringBuilder kids = new StringBuilder();
		for (int i = 0; i < pages; i++) {
			kids.append(4 + 2 * i).append(" 0 R ");
		}
		objects.add("<< /Type /Catalog /Pages 2 0 R >>");
		objects.add("<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + pages + " >>");
		objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
		for (int i = 0; i < pages; i++) {
			StringBuilder text = new StringBuilder("BT /F1 " + fontSize + " Tf " + MARGIN + " "
					+ (PAGE_HEIGHT - MARGIN - fontSize) + " Td " + leading + " TL\n");
			for (String line : wrapped.subList(i * perPage, Math.min(wrapped.size(), (i + 1) * perPage))) {
				text.append('(').append(escape(line)).append(") Tj T*\n");
			}
			text.append("ET");
			objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 " + PAGE_HEIGHT
					+ "] /Resources << /Font << /F1 3 0 R >> >> /Contents " + (5 + 2 * i) + " 0 R >>");
			objects.add("<< /Length " + text.length() + " >>\nstream\n" + text + "\nendstream");
		}
		return file(objects);
	}

	private static byte[] file(List<String> objects) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		write(out, "%PDF-1.4\n");
		int[] offsets = new int[objects.size()];
		for (int i = 0; i < offsets.length; i++) {
			offsets[i] = out.size();
			write(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
		}
		int xref = out.size();
		StringBuilder tail = new StringBuilder("xref\n0 " + (offsets.length + 1) + "\n0000000000 65535 f \n");
		for (int offset : offsets) {
			tail.append(String.format(Locale.ROOT, "%010d 00000 n \n", offset));
		}
		tail.append("trailer\n<< /Size ").append(offsets.length + 1).append(" /Root 1 0 R >>\nstartxref\n").append(xref)
			.append("\n%%EOF\n");
		write(out, tail.toString());
		return out.toByteArray();
	}

	private static void wrap(String line, int perLine, List<String> into) {
		String rest = line;
		while (rest.length() > perLine) {
			int cut = rest.lastIndexOf(' ', perLine);
			if (cut <= 0) {
				cut = perLine;
			}
			into.add(rest.substring(0, cut));
			rest = rest.substring(cut).trim();
		}
		into.add(rest);
	}

	private static String ascii(String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^ -~]", "?");
	}

	private static String escape(String s) {
		return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
	}

	private static void write(ByteArrayOutputStream out, String s) {
		out.writeBytes(s.getBytes(StandardCharsets.US_ASCII));
	}
}
