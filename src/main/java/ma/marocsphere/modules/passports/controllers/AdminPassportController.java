package ma.marocsphere.modules.passports.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.passports.dto.PassportDtos;
import ma.marocsphere.modules.passports.models.Passport;
import ma.marocsphere.modules.passports.services.PassportService;
import ma.marocsphere.modules.passports.services.PassportViewer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff write the passports with the artisans, and say what they saw themselves (D-215). */
@RestController
@RequestMapping("/api/admin/passports")
@StaffOnly
public class AdminPassportController {

	private final PassportService passports;
	private final PassportViewer viewer;

	public AdminPassportController(PassportService passports, PassportViewer viewer) {
		this.passports = passports;
		this.viewer = viewer;
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping
	public ApiResponse<List<PassportDtos.StaffPassport>> passports(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) Boolean published) {
		Page<Passport> page = passports.staffPage(q, published, paging.pageable(Sort.by(Sort.Direction.DESC, "number")));
		return ApiResponse.page(viewer.staff(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<PassportDtos.StaffPassport> passport(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(passports.require(id)));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<PassportDtos.StaffPassport>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody PassportDtos.CreateRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.staff(passports.create(jwt.getSubject(), body))));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<PassportDtos.StaffPassport> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody PassportDtos.PassportRequest body) {
		return ApiResponse.ok(viewer.staff(passports.update(jwt.getSubject(), id, body)));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/{id}/publish")
	public ApiResponse<PassportDtos.StaffPassport> publish(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(passports.publish(id)), "Passport on the site");
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/{id}/withdraw")
	public ApiResponse<PassportDtos.StaffPassport> withdraw(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(passports.withdraw(id)), "Passport off the site");
	}
}
