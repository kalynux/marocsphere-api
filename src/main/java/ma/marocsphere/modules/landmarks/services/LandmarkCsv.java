package ma.marocsphere.modules.landmarks.services;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ma.marocsphere.modules.landmarks.dto.LandmarkDtos;
import ma.marocsphere.modules.landmarks.models.LandmarkCategory;

/**
 * Reads the admin's landmark CSV (inventory #100). The legacy columns are kept so existing files
 * still import: {@code name, category, zone, latitude, longitude} required;
 * {@code entry_price_mad, description, historical_period, unesco, intangible_heritage,
 * architectural_notes} optional; {@code price_category} accepted and ignored (worked out from the
 * fee, D-61). Unknown columns are ignored. An optional column the file leaves out keeps
 * the landmark's value on an update; an empty cell clears it.
 *
 * <p>RFC 4180: fields in double quotes may hold the delimiter, line breaks and {@code ""} for a
 * quote. The delimiter is {@code ,} or {@code ;} (what a French-locale spreadsheet writes), chosen
 * from the header line; with {@code ;}, a decimal comma is accepted. UTF-8, with or without BOM.
 */
final class LandmarkCsv {

	static final Set<String> REQUIRED = Set.of("name", "category", "zone", "latitude", "longitude");

	/** The file: the columns its header names, and its rows. */
	record Sheet(Set<String> columns, List<Row> rows) {
	}

	/** One record: {@code line} is where it starts in the file (the header is line 1). */
	record Row(int line, Map<String, String> values) {
	}

	/** A row that cannot become a landmark; the message names the column. */
	static final class RowError extends RuntimeException {

		RowError(String message) {
			super(message);
		}
	}

	/** The header could not be used: missing columns, or an empty file. */
	static final class HeaderError extends RuntimeException {

		HeaderError(String message) {
			super(message);
		}
	}

	private LandmarkCsv() {
	}

	static Sheet parse(byte[] bytes) {
		String text = new String(bytes, StandardCharsets.UTF_8);
		if (text.startsWith("\uFEFF")) {
			text = text.substring(1);
		}
		char delimiter = delimiterOf(text);
		List<Record> records = records(text, delimiter);
		if (records.isEmpty() || records.getFirst().isBlank()) {
			throw new HeaderError("The file is empty: the first line must name the columns");
		}
		List<String> header = records.getFirst().fields().stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).toList();
		List<String> missing = REQUIRED.stream().filter(c -> !header.contains(c)).sorted().toList();
		if (!missing.isEmpty()) {
			throw new HeaderError("Missing columns: " + String.join(", ", missing));
		}
		List<Row> rows = new ArrayList<>();
		for (Record r : records.subList(1, records.size())) {
			if (r.isBlank()) {
				continue;
			}
			Map<String, String> values = new HashMap<>();
			for (int i = 0; i < header.size() && i < r.fields().size(); i++) {
				String v = r.fields().get(i).strip();
				if (!v.isEmpty()) {
					values.putIfAbsent(header.get(i), v);
				}
			}
			rows.add(new Row(r.line(), values));
		}
		return new Sheet(Set.copyOf(header), rows);
	}

	/** The row as a request: the bean validation of {@link LandmarkDtos.Request} then applies. */
	static LandmarkDtos.Request request(Row row, boolean decimalComma) {
		Map<String, String> v = row.values();
		return new LandmarkDtos.Request(v.get("name"), v.get("description"), category(v.get("category")), v.get("zone"),
				number(v.get("latitude"), "latitude", decimalComma), number(v.get("longitude"), "longitude", decimalComma),
				fee(v.get("entry_price_mad"), decimalComma), yesNo(v.get("unesco")), v.get("historical_period"),
				v.get("architectural_notes"), v.get("intangible_heritage"));
	}

	static boolean semicolons(byte[] bytes) {
		return delimiterOf(new String(bytes, StandardCharsets.UTF_8)) == ';';
	}

	static LandmarkCategory category(String value) {
		if (value == null) {
			return null;
		}
		String code = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
			.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
		try {
			return LandmarkCategory.valueOf(code);
		}
		catch (IllegalArgumentException ex) {
			throw new RowError("category: \"" + value + "\" is not one of " + Arrays.toString(LandmarkCategory.values()));
		}
	}

	private static Double number(String value, String column, boolean decimalComma) {
		if (value == null) {
			return null;
		}
		try {
			return Double.valueOf(decimalComma ? value.replace(',', '.') : value);
		}
		catch (NumberFormatException ex) {
			throw new RowError(column + ": \"" + value + "\" is not a number");
		}
	}

	/** MAD, at most two decimals, to minor units. */
	private static Long fee(String value, boolean decimalComma) {
		if (value == null) {
			return 0L;
		}
		try {
			BigDecimal mad = new BigDecimal(decimalComma ? value.replace(',', '.') : value);
			if (mad.scale() > 2) {
				throw new RowError("entry_price_mad: \"" + value + "\" has more than 2 decimals");
			}
			return mad.movePointRight(2).longValueExact();
		}
		catch (NumberFormatException | ArithmeticException ex) {
			throw new RowError("entry_price_mad: \"" + value + "\" is not an amount in MAD");
		}
	}

	private static Boolean yesNo(String value) {
		if (value == null) {
			return false;
		}
		return switch (value.trim().toLowerCase(Locale.ROOT)) {
			case "true", "yes", "oui", "1", "y", "o" -> true;
			case "false", "no", "non", "0", "n" -> false;
			default -> throw new RowError("unesco: \"" + value + "\" is not true or false");
		};
	}

	// ── RFC 4180 ─────────────────────────────────────────────────────────────

	private record Record(int line, List<String> fields) {

		boolean isBlank() {
			return fields.stream().allMatch(String::isBlank);
		}
	}

	/** {@code ;} when the header line has more of them than commas, outside quotes. */
	private static char delimiterOf(String text) {
		int commas = 0;
		int semicolons = 0;
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '"') {
				quoted = !quoted;
			}
			else if (!quoted && (c == '\n' || c == '\r')) {
				break;
			}
			else if (!quoted && c == ',') {
				commas++;
			}
			else if (!quoted && c == ';') {
				semicolons++;
			}
		}
		return semicolons > commas ? ';' : ',';
	}

	private static List<Record> records(String text, char delimiter) {
		List<Record> records = new ArrayList<>();
		List<String> fields = new ArrayList<>();
		StringBuilder field = new StringBuilder();
		boolean quoted = false;
		int line = 1;
		int start = 1;
		int i = 0;
		while (i < text.length()) {
			char c = text.charAt(i);
			if (quoted) {
				if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
					field.append('"');
					i += 2;
					continue;
				}
				if (c == '"') {
					quoted = false;
				}
				else {
					if (c == '\n') {
						line++;
					}
					field.append(c);
				}
				i++;
				continue;
			}
			if (c == '"' && field.isEmpty()) {
				quoted = true;
			}
			else if (c == delimiter) {
				fields.add(field.toString());
				field.setLength(0);
			}
			else if (c == '\r' || c == '\n') {
				if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
					i++;
				}
				fields.add(field.toString());
				field.setLength(0);
				records.add(new Record(start, fields));
				fields = new ArrayList<>();
				line++;
				start = line;
			}
			else {
				field.append(c);
			}
			i++;
		}
		if (!field.isEmpty() || !fields.isEmpty()) {
			fields.add(field.toString());
			records.add(new Record(start, fields));
		}
		return records;
	}
}
