package ma.marocsphere.core.database;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MigrationCliTests {

	@Test
	void parsesTheThreeValidCommands() {
		assertThat(MigrationCli.parse(new String[] { "status" })).isEqualTo(new MigrationCli.Command("status", false));
		assertThat(MigrationCli.parse(new String[] { "up" })).isEqualTo(new MigrationCli.Command("up", false));
		assertThat(MigrationCli.parse(new String[] { "up", "--dry-run" }))
			.isEqualTo(new MigrationCli.Command("up", true));
	}

	@Test
	void rejectsAnythingElseWithoutStartingSpring() {
		assertThat(MigrationCli.parse(new String[] {})).isNull();
		assertThat(MigrationCli.parse(new String[] { "down" })).isNull();
		assertThat(MigrationCli.parse(new String[] { "status", "--dry-run" })).isNull();
		assertThat(MigrationCli.run(Object.class, new String[] { "down" })).isEqualTo(2);
	}
}
