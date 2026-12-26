package ma.marocsphere.modules.payouts.models;

import java.math.BigInteger;

/**
 * A Moroccan RIB: 24 digits, the bank (3), the town (3), the account (16) and a check key (2). The key
 * catches a mistyped digit or two swapped ones; it does not prove that the account exists.
 */
public final class Rib {

	private static final int LENGTH = 24;
	private static final BigInteger MODULUS = BigInteger.valueOf(97);

	private Rib() {
	}

	/** Without its spaces: people copy it from their bank's paper in groups. */
	public static String digits(String typed) {
		return typed.replace(" ", "");
	}

	public static boolean isComplete(String digits) {
		return digits.matches("[0-9]{" + LENGTH + "}");
	}

	/** For a complete RIB. The key is 97 less the remainder of the first 22 digits followed by 00, so from 01 to 97. */
	public static boolean hasRightKey(String digits) {
		int remainder = new BigInteger(digits.substring(0, 22) + "00").mod(MODULUS).intValue();
		return 97 - remainder == Integer.parseInt(digits.substring(22));
	}

	public static String last4(String digits) {
		return digits.length() < 4 ? null : digits.substring(digits.length() - 4);
	}

	/** {@code ********************1234}; null when nothing is known of it. */
	public static String masked(String last4) {
		return last4 == null ? null : "*".repeat(LENGTH - last4.length()) + last4;
	}
}
