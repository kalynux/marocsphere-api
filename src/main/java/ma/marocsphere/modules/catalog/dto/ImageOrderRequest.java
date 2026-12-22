package ma.marocsphere.modules.catalog.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

/** {@code PUT /api/artisan/products/{id}/images/order}: every image id, in the new order. */
public record ImageOrderRequest(@NotNull(message = "imageIds is required") List<String> imageIds) {
}
