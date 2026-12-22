package ma.marocsphere.core.images;

import java.util.List;

import jakarta.validation.constraints.NotNull;

/** {@code PUT …/images/order} (products, experiences): every image id, in the new order. */
public record ImageOrderRequest(@NotNull(message = "imageIds is required") List<String> imageIds) {
}
