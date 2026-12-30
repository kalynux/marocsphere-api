package ma.marocsphere.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The community (launch plan P6.1, D-103): the travellers' posts, their likes and the interest groups.
 *
 * @param enabled {@code COMMUNITY_ENABLED} (true). Off, its public and client routes answer
 * {@code 503 COMMUNITY_DISABLED} and the apps hide it; staff keep theirs
 * @param autoHideReports {@code COMMUNITY_AUTO_HIDE_REPORTS} (3): a post reported by this many people with a
 * confirmed address is hidden until staff look at it
 */
@Validated
@ConfigurationProperties("marocsphere.community")
public record CommunityProperties(
		@NotNull(message = "COMMUNITY_ENABLED must be true or false") Boolean enabled,
		@NotNull(message = "COMMUNITY_AUTO_HIDE_REPORTS must be set")
		@Min(value = 1, message = "COMMUNITY_AUTO_HIDE_REPORTS must be at least 1") Integer autoHideReports) {

	public boolean isOff() {
		return !enabled;
	}
}
