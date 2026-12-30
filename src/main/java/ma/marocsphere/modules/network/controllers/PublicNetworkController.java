package ma.marocsphere.modules.network.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.network.dto.NetworkDtos;
import ma.marocsphere.modules.network.models.Partner;
import ma.marocsphere.modules.network.models.PriceShare;
import ma.marocsphere.modules.network.services.NetworkService;
import ma.marocsphere.modules.network.services.PartnerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The private page of a partner (D-216). No account: the secret of their link comes in {@code X-Partner-Key}, never in the
 * address, so that no log keeps it.
 */
@RestController
@RequestMapping("/api/public/network")
public class PublicNetworkController {

	private static final String KEY = "X-Partner-Key";

	private final PartnerService partners;
	private final NetworkService network;

	public PublicNetworkController(PartnerService partners, NetworkService network) {
		this.partners = partners;
		this.network = network;
	}

	/** Who proposes a departure with this code. */
	@GetMapping("/codes/{code}")
	public ApiResponse<NetworkDtos.Proposer> proposer(@PathVariable String code) {
		Partner p = partners.proposer(code).orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "No such code"));
		return ApiResponse.ok(new NetworkDtos.Proposer(p.getCode(), p.getName(), p.getKind()));
	}

	/** Anybody asks to work with MarocSphere: staff answer them (D-217). */
	@PostMapping("/applications")
	public ApiResponse<Void> apply(@Valid @RequestBody NetworkDtos.ApplicationRequest body) {
		partners.apply(body);
		return ApiResponse.message("The team will answer you");
	}

	@GetMapping("/me")
	public ApiResponse<NetworkDtos.Me> me(@RequestHeader(name = KEY, required = false) String key) {
		return ApiResponse.ok(network.me(partners.requireKey(key)));
	}

	@GetMapping("/departures")
	public ApiResponse<List<NetworkDtos.SpaceDeparture>> departures(
			@RequestHeader(name = KEY, required = false) String key) {
		return ApiResponse.ok(network.departures(partners.requireKey(key)));
	}

	/** The agency agrees to sell it. */
	@PostMapping("/departures/{id}/accept")
	public ApiResponse<NetworkDtos.SpaceDeparture> accept(@RequestHeader(name = KEY, required = false) String key,
			@PathVariable String id) {
		Partner p = partners.requireKey(key);
		network.accept(p, id);
		return ApiResponse.ok(network.departure(p, id));
	}

	/** The animator, the cooperative or the agency: how many of them came. */
	@PutMapping("/departures/{id}/seats/{seatId}/presence")
	public ApiResponse<NetworkDtos.SpaceDeparture> presence(@RequestHeader(name = KEY, required = false) String key,
			@PathVariable String id, @PathVariable String seatId, @Valid @RequestBody NetworkDtos.PeopleRequest body) {
		Partner p = partners.requireKey(key);
		network.markPresent(p, id, seatId, body.people());
		return ApiResponse.ok(network.departure(p, id));
	}

	/** The agency was paid by this traveller, for so many people. */
	@PostMapping("/departures/{id}/seats/{seatId}/receipt")
	public ApiResponse<NetworkDtos.SpaceDeparture> receipt(@RequestHeader(name = KEY, required = false) String key,
			@PathVariable String id, @PathVariable String seatId, @Valid @RequestBody NetworkDtos.PeopleRequest body) {
		Partner p = partners.requireKey(key);
		network.receipt(p, id, seatId, body.people());
		return ApiResponse.ok(network.departure(p, id));
	}

	/** A wrong one: it stays in the list, with the reason. */
	@PostMapping("/receipts/{id}/cancel")
	public ApiResponse<Void> cancelReceipt(@RequestHeader(name = KEY, required = false) String key,
			@PathVariable String id, @Valid @RequestBody NetworkDtos.TextRequest body) {
		network.cancelReceipt(partners.requireKey(key), id, body.text());
		return ApiResponse.message("Receipt cancelled");
	}

	/** The agency paid the guide, the workshop or the animator. */
	@PutMapping("/departures/{id}/shares/{role}")
	public ApiResponse<NetworkDtos.SpaceDeparture> paid(@RequestHeader(name = KEY, required = false) String key,
			@PathVariable String id, @PathVariable PriceShare.Role role, @RequestBody NetworkDtos.PaidRequest body) {
		Partner p = partners.requireKey(key);
		network.markPaid(p, id, role, body.paidOn());
		return ApiResponse.ok(network.departure(p, id));
	}

	/** Something is wrong: staff look at it. */
	@PostMapping("/departures/{id}/reports")
	public ApiResponse<Void> report(@RequestHeader(name = KEY, required = false) String key, @PathVariable String id,
			@Valid @RequestBody NetworkDtos.TextRequest body) {
		network.report(partners.requireKey(key), id, body.text());
		return ApiResponse.message("The team will look at it");
	}
}
