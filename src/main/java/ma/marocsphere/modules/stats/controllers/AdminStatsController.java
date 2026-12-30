package ma.marocsphere.modules.stats.controllers;

import java.time.LocalDate;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.stats.dto.MoneyDtos;
import ma.marocsphere.modules.stats.dto.StatsDtos;
import ma.marocsphere.modules.stats.dto.TodoDtos;
import ma.marocsphere.modules.stats.services.MoneyStatsService;
import ma.marocsphere.modules.stats.services.StatsService;
import ma.marocsphere.modules.stats.services.TodoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The platform statistics for the admin and data dashboards (3.10, inventory #2). */
@RestController
@RequestMapping("/api/admin/stats")
@StaffOnly
public class AdminStatsController {

	private final StatsService stats;
	private final MoneyStatsService money;
	private final TodoService todo;

	public AdminStatsController(StatsService stats, MoneyStatsService money, TodoService todo) {
		this.stats = stats;
		this.money = money;
		this.todo = todo;
	}

	@GetMapping
	@RequiresPermission(Permission.STATS_VIEW)
	public ApiResponse<StatsDtos.Stats> stats() {
		return ApiResponse.ok(stats.stats());
	}

	/** What waits for the caller and the next departures (D-217): every member may ask, each line has its permission. */
	@GetMapping("/todo")
	@RequiresPermission(inService = true)
	public ApiResponse<TodoDtos.Todo> todo() {
		return ApiResponse.ok(todo.todo());
	}

	/**
	 * The money of a period (P3.3, D-91): both days included, in Moroccan time; by default the current month and
	 * the 11 before it.
	 */
	@GetMapping("/money")
	@RequiresPermission(Permission.STATS_VIEW)
	public ApiResponse<MoneyDtos.Money> money(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return ApiResponse.ok(money.money(from, to));
	}
}
