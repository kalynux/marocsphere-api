package ma.marocsphere.modules.network.controllers;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.network.dto.NetworkDtos;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.models.PartnerApplication;
import ma.marocsphere.modules.network.models.PartnerKind;
import ma.marocsphere.modules.network.services.DealService;
import ma.marocsphere.modules.network.services.NetworkService;
import ma.marocsphere.modules.network.services.PartnerService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff keep the partners, say who sells each departure, read the reports and the results (D-216). */
@RestController
@RequestMapping("/api/admin/network")
@StaffOnly
public class AdminNetworkController {

	private final PartnerService partners;
	private final DealService deals;
	private final NetworkService network;
	private final DepartureService departures;

	public AdminNetworkController(PartnerService partners, DealService deals, NetworkService network,
			DepartureService departures) {
		this.partners = partners;
		this.deals = deals;
		this.network = network;
		this.departures = departures;
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/partners")
	public ApiResponse<List<NetworkDtos.StaffPartner>> partners(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) PartnerKind kind) {
		Page<Partner> page = partners.page(q, kind, paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(page.getContent().stream().map(NetworkDtos.StaffPartner::of).toList(), PageMeta.from(page));
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/partners/{id}")
	public ApiResponse<NetworkDtos.StaffPartner> partner(@PathVariable String id) {
		return ApiResponse.ok(NetworkDtos.StaffPartner.of(partners.require(id)));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/partners")
	public ResponseEntity<ApiResponse<NetworkDtos.StaffPartner>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody NetworkDtos.NewPartner body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(NetworkDtos.StaffPartner.of(partners.create(jwt.getSubject(), body))));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PutMapping("/partners/{id}")
	public ApiResponse<NetworkDtos.StaffPartner> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody NetworkDtos.PartnerRequest body) {
		return ApiResponse.ok(NetworkDtos.StaffPartner.of(partners.update(jwt.getSubject(), id, body)));
	}

	/** A new private link, read once: the one before stops working. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/partners/{id}/key")
	public ApiResponse<NetworkDtos.PartnerKey> key(@PathVariable String id) {
		return ApiResponse.ok(new NetworkDtos.PartnerKey(partners.newKey(id)));
	}

	/** Their link and their code stop at once. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/partners/{id}/suspend")
	public ApiResponse<NetworkDtos.StaffPartner> suspend(@PathVariable String id,
			@Valid @RequestBody NetworkDtos.TextRequest body) {
		return ApiResponse.ok(NetworkDtos.StaffPartner.of(partners.suspend(id, body.text())), "Partner suspended");
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/partners/{id}/resume")
	public ApiResponse<NetworkDtos.StaffPartner> resume(@PathVariable String id) {
		return ApiResponse.ok(NetworkDtos.StaffPartner.of(partners.resume(id)), "Partner back");
	}

	/** Those who ask to work with MarocSphere, the first first (D-217). */
	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/applications")
	public ApiResponse<List<NetworkDtos.StaffApplication>> applications(@Valid PageQuery paging) {
		Page<PartnerApplication> page = partners.applications(paging.pageable(Sort.by("createdAt", "_id")));
		return ApiResponse.page(page.getContent().stream().map(NetworkDtos.StaffApplication::of).toList(), PageMeta.from(page));
	}

	/** They become a partner; what they wrote is erased. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/applications/{id}/accept")
	public ApiResponse<NetworkDtos.StaffPartner> acceptApplication(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody NetworkDtos.AcceptRequest body) {
		return ApiResponse.ok(NetworkDtos.StaffPartner.of(partners.accept(jwt.getSubject(), id, body.cooperativeId())));
	}

	/** Not for now: what they wrote is erased. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@DeleteMapping("/applications/{id}")
	public ApiResponse<Void> declineApplication(@PathVariable String id) {
		partners.decline(id);
		return ApiResponse.message("Application closed");
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/departures/{id}")
	public ApiResponse<NetworkDtos.StaffDeal> deal(@PathVariable String id) {
		return ApiResponse.ok(network.deal(id));
	}

	/** Another agency, or other amounts, and the agency has to agree again. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PutMapping("/departures/{id}")
	public ApiResponse<NetworkDtos.StaffDeal> writeDeal(@PathVariable String id,
			@Valid @RequestBody NetworkDtos.DealRequest body) {
		deals.write(departures.require(id), body);
		return ApiResponse.ok(network.deal(id));
	}

	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/reports")
	public ApiResponse<List<NetworkDtos.StaffReport>> reports(@Valid PageQuery paging,
			@RequestParam(required = false) Boolean open) {
		Page<NetworkDtos.StaffReport> page = network.reports(open, paging.pageable(Sort.unsorted()));
		return ApiResponse.page(page.getContent(), PageMeta.from(page));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/reports/{id}/close")
	public ApiResponse<NetworkDtos.StaffReport> closeReport(@PathVariable String id,
			@Valid @RequestBody NetworkDtos.TextRequest body) {
		return ApiResponse.ok(network.closeReport(id, body.text()));
	}

	/** Of the departures whose first day is between the two, a year at most. */
	@RequiresPermission(Permission.COOPERATIVES_VIEW)
	@GetMapping("/results")
	public ApiResponse<NetworkDtos.Results> results(
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return ApiResponse.ok(network.results(from, to));
	}
}
