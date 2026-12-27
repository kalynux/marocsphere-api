package ma.marocsphere.core.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PersonalDataTests {

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			no account for amina.tazi+shop@example.co.ma today | no account for [email] today
			call +212 600-000-000 now | call [number] now
			RIB 007780000123456789012345 | RIB [number]
			call 0612-34-56-78 now | call [number] now
			IBAN MA64007780000123456789012345 refused | IBAN [number] refused
			IBAN MA64 0077 8000 0123 4567 8901 2345 refused | IBAN [number] refused
			failed for https://api.example.com/x?q=tapis%20(laine)%20Fatima: 500 | failed for https://api.example.com/x 500
			card 4242 4242 4242 4242 refused | card [number] refused
			from 203.112.100.200: refused | from [address]: refused
			from 41.92.1.10. | from [address].
			from 2001:db8::1 refused | from [address] refused
			from 2001:0db8:85a3:0000:0000:8a2e:0370:7334 | from [address]
			GET https://api.example.com/x?email=a%40b.com failed | GET https://api.example.com/x failed
			page /reset-password#abcDEF123 | page /reset-password
			key sk_live_abc123 refused | key [key] refused
			token abcdefghijklmnopqrstuvwxyz-ABCDEFGHIJ_0123456789 | token [token]
			E11000 dup key: { nameKey: "amina" } | E11000 dup key: {[hidden]}
			""")
	void hidesWhatNamesAPersonOrOpensADoor(String text, String masked) {
		assertThat(PersonalData.mask(text)).isEqualTo(masked);
	}

	@ParameterizedTest
	@ValueSource(strings = { "Cannot read properties of undefined (reading 'title')",
			"booking 64f0c2a19be3d1a2b3c4d5e6 at 2026-12-27T07:00:00Z", "last ended 2026-12-15 07:00",
			"3f2b8c1e-7a4d-4e8b-9c1f-0a2b3c4d5e6f is not there", "expected 3 items, got 12", "at 07:00:00", "Foo::bar in 1.2.3", "" })
	void leavesTheRestReadable(String text) {
		assertThat(PersonalData.mask(text)).isEqualTo(text);
	}

	/** The text may come from anyone, as long as the form allows. */
	@Test
	@Timeout(20)
	void staysFastOnHostileText() {
		for (String piece : new String[] { "a", "a@", "1 ", "-", "a-", "/", "/a", "?", "1a", "dup key: {", "a@a.", "1.", "a:", "::" }) {
			String text = piece.repeat(16_000 / piece.length());
			long start = System.nanoTime();
			PersonalData.mask(text);
			AppErrors.frames("at " + text);
			AppErrors.frames((piece + "\n").repeat(16_000 / (piece.length() + 1)));
			assertThat(Duration.ofNanos(System.nanoTime() - start)).as(piece).isLessThan(Duration.ofSeconds(2));
		}
	}

	@Test
	void readsTheStacksOfTheBrowsersOldestCallFirst() {
		var chrome = AppErrors.frames("""
				TypeError: Cannot read properties of undefined
				    at ProductPage.open (https://www.example.com/chunk-AB12CD34.js?v=1:10:2045)
				    at https://www.example.com/main-AB12CD34.js:1:99
				""");
		assertThat(chrome).extracting(f -> f.getFilename() + " " + f.getFunction() + " " + f.getLineno() + ":" + f.getColno())
			.containsExactly("https://www.example.com/main-AB12CD34.js null 1:99",
					"https://www.example.com/chunk-AB12CD34.js ProductPage.open 10:2045");
		var firefox = AppErrors.frames("open@https://www.example.com/chunk-AB12CD34.js:10:2045\n@https://www.example.com/main.js:1:99");
		assertThat(firefox).extracting(f -> f.getFunction()).containsExactly("", "open");
	}
}
