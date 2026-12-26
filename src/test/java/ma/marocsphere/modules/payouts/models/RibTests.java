package ma.marocsphere.modules.payouts.models;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The check key of a Moroccan RIB: its last two digits (launch plan P1.11, D-81). */
class RibTests {

	/** The public example of a Moroccan account in the IBAN registry, two made-up ones, and a key of 97. */
	@ParameterizedTest
	@ValueSource(strings = { "011519000001205000534921", "999000000000000000000170", "999000000000000000000267",
			"000000000000000000009797" })
	void aRibWithItsKeyIsAccepted(String rib) {
		assertThat(Rib.hasRightKey(rib)).isTrue();
	}

	/** One digit wrong, two digits swapped, another key, and keys that do not exist (00 for 97, 98 for 01). */
	@ParameterizedTest
	@ValueSource(strings = { "011519000001205000534821", "011519000001205000354921", "011519000001205000534922",
			"999000000000000000001234", "000000000000000000009700" })
	void aMistypedRibIsRefused(String rib) {
		assertThat(Rib.hasRightKey(rib)).isFalse();
	}
}
