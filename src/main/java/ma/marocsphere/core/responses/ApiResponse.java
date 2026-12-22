package ma.marocsphere.core.responses;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The success envelope every endpoint returns — the same shape as wi-mall's {@code responses.ts}:
 *
 * <pre>
 *   { "success": true, "data": ..., "meta": {...}?, "message": "..."? }
 * </pre>
 *
 * <ul>
 *   <li>{@code data} is always present: an object, a list, or {@code null}.</li>
 *   <li>{@code meta} carries pagination ({@link PageMeta}); omitted when there is none.</li>
 *   <li>{@code message} is an optional human-readable note; omitted when there is none.</li>
 * </ul>
 *
 * Errors use a different envelope: see {@code core.errors.ApiError}.
 *
 * <p>Controllers return these from their methods, for example
 * {@code return ApiResponse.ok(product);} or, for a 201,
 * {@code return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(product));}.
 */
public record ApiResponse<T>(
		boolean success,
		@JsonInclude(JsonInclude.Include.ALWAYS) T data,
		@JsonInclude(JsonInclude.Include.NON_NULL) PageMeta meta,
		@JsonInclude(JsonInclude.Include.NON_NULL) String message) {

	/** {@code { success: true, data }} */
	public static <T> ApiResponse<T> ok(T data) {
		return new ApiResponse<>(true, data, null, null);
	}

	/** {@code { success: true, data, message }} */
	public static <T> ApiResponse<T> ok(T data, String message) {
		return new ApiResponse<>(true, data, null, message);
	}

	/** {@code { success: true, data: [...], meta: { total, page, limit, pages } }} */
	public static <T> ApiResponse<List<T>> page(List<T> items, PageMeta meta) {
		return new ApiResponse<>(true, items, meta, null);
	}

	/** {@code { success: true, data: null, message }} — for actions whose only result is an acknowledgement. */
	public static ApiResponse<Void> message(String message) {
		return new ApiResponse<>(true, null, null, message);
	}
}
