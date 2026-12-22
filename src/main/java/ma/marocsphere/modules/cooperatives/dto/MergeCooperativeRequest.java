package ma.marocsphere.modules.cooperatives.dto;

import jakarta.validation.constraints.NotBlank;

/** {@code POST /api/admin/cooperatives/{id}/merge}: the cooperative that stays. */
public record MergeCooperativeRequest(@NotBlank(message = "intoId is required") String intoId) {
}
