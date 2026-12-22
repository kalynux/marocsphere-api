package ma.marocsphere.core.seed;

import static org.assertj.core.api.Assertions.assertThat;

import ma.marocsphere.MarocSphereApplication;
import org.junit.jupiter.api.Test;

class SeedCliTests {

	@Test
	void parsesTheTwoValidForms() {
		assertThat(SeedCli.parse(new String[] {})).isFalse();
		assertThat(SeedCli.parse(new String[] { "--dry-run" })).isTrue();
	}

	@Test
	void anythingElseIsAUsageError() {
		assertThat(SeedCli.parse(new String[] { "up" })).isNull();
		assertThat(SeedCli.parse(new String[] { "--dry-run", "--force" })).isNull();
		assertThat(SeedCli.run(MarocSphereApplication.class, new String[] { "--force" })).isEqualTo(2);
	}
}
