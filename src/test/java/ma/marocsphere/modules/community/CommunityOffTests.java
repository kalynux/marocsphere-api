package ma.marocsphere.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;

/** The community turned off by its owner (launch plan P6.1, D-103). */
@TestPropertySource(properties = "marocsphere.community.enabled=false")
@ExtendWith(OutputCaptureExtension.class)
class CommunityOffTests extends ApiTest {

	@Test
	void theAppsAreToldAndOnlyStaffGoOn(CapturedOutput log) throws Exception {
		User client = user(Role.CLIENT);
		getAs(null, "/api/public/platform").andExpect(jsonPath("$.data.disabled.length()").value(1))
			.andExpect(jsonPath("$.data.disabled[0]").value("COMMUNITY"));
		for (String path : new String[] { "/api/public/community/posts", "/api/public/community/groups/food",
				"/api/client/community/posts", "/api/client/community/groups", "/api/client/community/blocks",
				"/api/public/community/trips", "/api/client/community/trips" }) {
			getAs(path.startsWith("/api/public") ? null : client, path).andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.error.code").value("COMMUNITY_DISABLED"));
		}
		getAs(null, "/api/client/community/posts").andExpect(status().isUnauthorized());
		getAs(user(Role.SUPPORT), "/api/admin/community/posts").andExpect(status().isOk());
		getAs(user(Role.SUPPORT), "/api/admin/community/groups").andExpect(jsonPath("$.data.length()").value(8));
		// Off on purpose is no failure: an ERROR line would warn the owner at each call.
		assertThat(log.getAll()).doesNotContain("COMMUNITY_DISABLED on");
	}
}
