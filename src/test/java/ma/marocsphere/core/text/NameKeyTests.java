package ma.marocsphere.core.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NameKeyTests {

	@Test
	void ignoresCaseAccentsSpacesAndPunctuation() {
		assertThat(NameKey.of("Coopérative  Tissage-Aït")).isEqualTo("cooperativetissageait");
		assertThat(NameKey.of("cooperative tissage ait")).isEqualTo(NameKey.of("Coopérative  Tissage-Aït"));
	}

	@Test
	void keepsArabicLettersAndDigits() {
		assertThat(NameKey.of("تعاونية 2")).isEqualTo("تعاونية2");
	}

	@Test
	void nullIsEmpty() {
		assertThat(NameKey.of(null)).isEmpty();
	}
}
