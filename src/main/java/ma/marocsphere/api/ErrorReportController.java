package ma.marocsphere.api;

import jakarta.validation.Valid;
import ma.marocsphere.core.monitoring.AppErrorReport;
import ma.marocsphere.core.monitoring.AppErrors;
import ma.marocsphere.core.ratelimit.LimitedAction;
import ma.marocsphere.core.ratelimit.RateLimiter;
import ma.marocsphere.core.responses.ApiResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/public/error-reports}: the three apps tell of their unexpected errors (launch plan P1.13, D-85). */
@RestController
@RequestMapping("/api/public/error-reports")
public class ErrorReportController {

	private final AppErrors errors;
	private final RateLimiter limiter;

	public ErrorReportController(AppErrors errors, RateLimiter limiter) {
		this.errors = errors;
		this.limiter = limiter;
	}

	/** Open to anyone, so limited per internet address ({@code RouteLimits}) and for everybody together. */
	@PostMapping
	public ApiResponse<Void> report(@Valid @RequestBody AppErrorReport body) {
		limiter.count(LimitedAction.ERROR_REPORT_TOTAL, "everybody");
		errors.report(body);
		return ApiResponse.message("Error noted");
	}
}
