package ma.marocsphere.modules.reports.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.reports.dto.ReportDtos;
import ma.marocsphere.modules.reports.models.ReportCase;
import ma.marocsphere.modules.reports.models.ReportItemType;
import ma.marocsphere.modules.reports.models.ReportReason;
import ma.marocsphere.modules.reports.services.ReportCaseService;
import ma.marocsphere.modules.reports.services.ReportCaseViewer;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What people reported, one case per item, and what staff decide about it (P3.4, D-94). */
@RestController
@RequestMapping("/api/admin/report-cases")
@StaffOnly
public class AdminReportCaseController {

	private final ReportCaseService cases;
	private final ReportCaseViewer viewer;

	public AdminReportCaseController(ReportCaseService cases, ReportCaseViewer viewer) {
		this.cases = cases;
		this.viewer = viewer;
	}

	/** {@code open} true (default): the one that waits longest first; false: the decided ones, latest first. */
	@RequiresPermission(Permission.REPORTS_VIEW)
	@GetMapping
	public ApiResponse<List<ReportDtos.CaseRow>> list(@Valid PageQuery paging,
			@RequestParam(defaultValue = "true") boolean open, @RequestParam(required = false) ReportItemType itemType,
			@RequestParam(required = false) ReportReason reason, @RequestParam(required = false) String ownerUserId) {
		Page<ReportCase> page = cases.page(new ReportCaseService.Filter(open, itemType, reason, ownerUserId), paging);
		return ApiResponse.page(viewer.rows(page.getContent()), PageMeta.from(page));
	}

	/** In the audit log when it shows a private message. */
	@RequiresPermission(Permission.REPORTS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<ReportDtos.CaseView> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.view(cases.require(id)));
	}

	/** Oldest first, as the two people read it. Each call is in the audit log. */
	@RequiresPermission(Permission.REPORTED_CONVERSATIONS_VIEW)
	@GetMapping("/{id}/messages")
	public ApiResponse<List<ReportDtos.CaseMessage>> messages(@PathVariable String id,
			@RequestParam(required = false) String before, @RequestParam(required = false) String after,
			@RequestParam(required = false) Integer limit) {
		ReportCase reportCase = cases.require(id);
		return ApiResponse.ok(viewer.messages(reportCase, cases.messages(reportCase, before, after, limit)));
	}

	@RequiresPermission(Permission.REPORTS_HANDLE)
	@PostMapping("/{id}/dismiss")
	public ApiResponse<ReportDtos.CaseView> dismiss(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) ReportDtos.DecisionRequest body) {
		return ApiResponse.ok(viewer.view(cases.dismiss(jwt.getSubject(), id, body == null ? null : body.reason())),
				"Reports dismissed");
	}

	/** Also needs CATALOG_MODERATE (product, experience) or REVIEWS_MODERATE (review). */
	@RequiresPermission(Permission.REPORTS_HANDLE)
	@PostMapping("/{id}/hide")
	public ApiResponse<ReportDtos.CaseView> hide(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody ReportDtos.HideRequest body) {
		return ApiResponse.ok(viewer.view(cases.hide(jwt.getSubject(), id, body.reason())), "Item hidden");
	}

	/** Also needs ACCOUNTS_SUSPEND. */
	@RequiresPermission(Permission.REPORTS_HANDLE)
	@PostMapping("/{id}/suspend")
	public ApiResponse<ReportDtos.CaseView> suspend(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) ReportDtos.DecisionRequest body) {
		return ApiResponse.ok(viewer.view(cases.suspend(jwt.getSubject(), id, body == null ? null : body.reason())),
				"Account suspended");
	}
}
