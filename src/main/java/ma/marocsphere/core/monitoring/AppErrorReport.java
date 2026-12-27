package ma.marocsphere.core.monitoring;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * An unexpected error of one of the apps (launch plan P1.13, D-85). A fixed form on purpose: the apps cannot send
 * anything else about the visitor.
 *
 * @param name the kind of error, such as {@code TypeError}
 * @param stack as the browser or Node wrote it
 * @param page the path of the page; what follows {@code ?} or {@code #} is dropped
 * @param requestId of the API call that failed, when the error comes from one
 * @param release the version of the app
 */
public record AppErrorReport(
		@NotNull App app,
		@NotBlank @Size(max = 100) String name,
		@Size(max = 2000) String message,
		@Size(max = 16000) String stack,
		@Size(max = 500) String page,
		@Pattern(regexp = "[A-Za-z0-9._-]{1,64}", message = "must be the X-Request-Id of an answer") String requestId,
		@Pattern(regexp = "[A-Za-z0-9._-]{1,64}", message = "must hold letters, digits, dots, dashes or underscores")
		String release) {

	public enum App {
		LANDING,
		/** The landing site's own server, which renders its pages. */
		LANDING_SERVER,
		PARTNER,
		ADMIN
	}
}
