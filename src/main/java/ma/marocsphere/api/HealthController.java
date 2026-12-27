package ma.marocsphere.api;

import java.util.Map;

import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.responses.ApiResponse;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Two health checks that answer different questions (same split as jovi-mall):
 *
 * <ul>
 *   <li>{@code /api/health/live}: is this process alive? Touches nothing. Docker's HEALTHCHECK
 *       uses it, and a failure there means "restart the container". A database outage must not
 *       cause restarts, so the database is deliberately not checked here.</li>
 *   <li>{@code /api/health/ready}: can this instance serve traffic? Pings MongoDB. 503 when it
 *       cannot. Used by deploy checks and monitoring. Also says whether the AI workflows answer
 *       ({@code checks.ai}: UP, DOWN, FAKE, NOT_CHECKED without {@code AI_HEALTH_URL}, or OFF), for
 *       information only: the platform works without the assistant, so this never fails.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

	private final MongoTemplate mongo;
	private final AiClient ai;

	public HealthController(MongoTemplate mongo, AiClient ai) {
		this.mongo = mongo;
		this.ai = ai;
	}

	@GetMapping("/live")
	ApiResponse<Map<String, String>> live() {
		return ApiResponse.ok(Map.of("status", "UP"));
	}

	@GetMapping("/ready")
	ApiResponse<Map<String, Object>> ready() {
		try {
			mongo.executeCommand(new Document("ping", 1));
		}
		catch (RuntimeException ex) {
			throw new AppException(ErrorCode.SYSTEM_NOT_READY, "MongoDB is not reachable",
					Map.of("mongo", "DOWN"));
		}
		return ApiResponse.ok(Map.of("status", "UP", "checks", Map.of("mongo", "UP", "ai", ai.health().name())));
	}
}
