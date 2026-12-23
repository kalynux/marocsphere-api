package ma.marocsphere.modules.pricing.controllers;

import java.util.List;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.pricing.dto.PricingDtos;
import ma.marocsphere.modules.pricing.services.PricingCatalog;
import ma.marocsphere.modules.pricing.services.PricingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Price predictions for the admin and data dashboards (3.9, inventory #111–113). Every call only
 * reads, so all are GET and need PRICING_VIEW (the legacy evolution was a POST).
 */
@RestController
@RequestMapping("/api/admin/pricing")
@StaffOnly
public class AdminPricingController {

	private final PricingService pricing;

	public AdminPricingController(PricingService pricing) {
		this.pricing = pricing;
	}

	@RequiresPermission(Permission.PRICING_VIEW)
	@GetMapping("/cities")
	public ApiResponse<List<String>> cities() {
		return ApiResponse.ok(PricingCatalog.CITIES);
	}

	@RequiresPermission(Permission.PRICING_VIEW)
	@GetMapping("/categories")
	public ApiResponse<List<PricingCatalog.Category>> categories() {
		return ApiResponse.ok(PricingCatalog.CATEGORIES);
	}

	@RequiresPermission(Permission.PRICING_VIEW)
	@GetMapping("/tiers")
	public ApiResponse<List<String>> tiers() {
		return ApiResponse.ok(PricingCatalog.TIERS);
	}

	/** One prediction per month from {@code from} to {@code to} ({@code yyyy-MM}, at most 36). */
	@RequiresPermission(Permission.PRICING_VIEW)
	@GetMapping("/evolution")
	public ApiResponse<PricingDtos.Evolution> evolution(@RequestParam(required = false) String city,
			@RequestParam(required = false) String category, @RequestParam(required = false) String item,
			@RequestParam(required = false) String tier, @RequestParam(required = false) String from,
			@RequestParam(required = false) String to, @RequestParam(required = false) Long referencePrice) {
		return ApiResponse.ok(pricing.evolution(new PricingService.Query(city, category, item, tier, from, to,
				referencePrice)));
	}
}
