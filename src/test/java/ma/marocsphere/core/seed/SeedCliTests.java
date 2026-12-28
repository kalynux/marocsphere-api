package ma.marocsphere.core.seed;

import static org.assertj.core.api.Assertions.assertThat;

import ma.marocsphere.MarocSphereApplication;
import org.junit.jupiter.api.Test;

class SeedCliTests {

	@Test
	void parsesTheValidForms() {
		assertThat(SeedCli.parse(new String[] {})).isEqualTo(new SeedCli.Options(false, false));
		assertThat(SeedCli.parse(new String[] { "--dry-run" })).isEqualTo(new SeedCli.Options(true, false));
		assertThat(SeedCli.parse(new String[] { "--preview" })).isEqualTo(new SeedCli.Options(false, true));
		assertThat(SeedCli.parse(new String[] { "--preview", "--dry-run" })).isEqualTo(new SeedCli.Options(true, true));
	}

	@Test
	void anythingElseIsAUsageError() {
		assertThat(SeedCli.parse(new String[] { "up" })).isNull();
		assertThat(SeedCli.parse(new String[] { "--dry-run", "--force" })).isNull();
		assertThat(SeedCli.parse(new String[] { "--preview", "--preview" })).isNull();
		assertThat(SeedCli.run(MarocSphereApplication.class, new String[] { "--force" })).isEqualTo(2);
	}
}
