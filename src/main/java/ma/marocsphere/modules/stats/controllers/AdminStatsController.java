package ma.marocsphere.modules.stats.controllers;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.stats.dto.StatsDtos;
import ma.marocsphere.modules.stats.services.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The platform statistics for the admin and data dashboards (3.10, inventory #2). */
@RestController
@RequestMapping("/api/admin/stats")
@StaffOnly
public class AdminStatsController {

	private final StatsService stats;

	public AdminStatsController(StatsService stats) {
		this.stats = stats;
	}

	@GetMapping
	@RequiresPermission(Permission.STATS_VIEW)
	public ApiResponse<StatsDtos.Stats> stats() {
		return ApiResponse.ok(stats.stats());
	}
}
