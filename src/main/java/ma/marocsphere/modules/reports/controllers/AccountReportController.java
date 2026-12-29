package ma.marocsphere.modules.reports.controllers;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.reports.dto.ReportDtos;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reports.services.ReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A client, an artisan or a guide reports something to MarocSphere (P3.4). */
@RestController
@RequestMapping("/api/account/reports")
@PreAuthorize("isAuthenticated()")
public class AccountReportController {

	private final ReportService reports;

	public AccountReportController(ReportService reports) {
		this.reports = reports;
	}

	@PostMapping
	public ResponseEntity<ApiResponse<ReportDtos.ReportView>> report(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ReportDtos.NewReport body) {
		ReportCase.Report r = reports.report(jwt.getSubject(), body);
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(new ReportDtos.ReportView(body.itemType(), body.itemId().trim(), r.reason(), r.note(),
					r.createdAt())));
	}
}
