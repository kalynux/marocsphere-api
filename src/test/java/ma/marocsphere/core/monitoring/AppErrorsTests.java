package ma.marocsphere.core.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import ma.marocsphere.core.monitoring.AppErrorReport.App;
import ma.marocsphere.support.MovingClock;
import org.junit.jupiter.api.Test;

/** What counts as one problem of the apps: each new one sends the owner a mail (P1.13, D-85). */
class AppErrorsTests {

	private final MovingClock clock = new MovingClock();
	private final AppErrors errors = new AppErrors(clock);

	private List<String> problem(App app, String message, String page) {
		AppErrorReport report = new AppErrorReport(app, "TypeError", message,
				"at open (https://www.example.com/chunk-AB12CD34.js:10:20)", page, null, null);
		return errors.problem(report, AppErrors.frames(report.stack()));
	}

	@Test
	void theSameErrorOnAnotherPageOrRecordIsTheSameProblem() {
		List<String> first = problem(App.LANDING, "no title for 64f0c2a19be3d1a2b3c4d5e6", "/products/64f0c2a19be3d1a2b3c4d5e6");
		assertThat(problem(App.LANDING, "no title for 64f0c2a19be3d1a2b3c4d5e7", "/products/64f0c2a19be3d1a2b3c4d5e7"))
			.isEqualTo(first);
		assertThat(problem(App.ADMIN, "no title for 64f0c2a19be3d1a2b3c4d5e6", null)).isNotEqualTo(first);
		assertThat(problem(App.LANDING, "no price", null)).isNotEqualTo(first);
	}

	/** Anyone may send a report: made-up errors must not fill the mailbox. */
	@Test
	void pastADaysShareTheNewProblemsAreOne() {
		String[] words = "one two three four five six seven eight nine ten".split(" ");
		List<String> known = problem(App.LANDING, "one one", null);
		for (int i = 1; i < AppErrors.PROBLEMS_A_DAY; i++) {
			problem(App.LANDING, words[i / 10] + " " + words[i % 10], null);
		}
		List<String> rest = problem(App.LANDING, "made up", null);
		assertThat(problem(App.ADMIN, "made up again", null)).isEqualTo(rest);
		assertThat(problem(App.LANDING, "one one", null)).isEqualTo(known).isNotEqualTo(rest);

		clock.forward(Duration.ofDays(1));
		assertThat(problem(App.LANDING, "made up", null)).isNotEqualTo(rest);
	}
}
