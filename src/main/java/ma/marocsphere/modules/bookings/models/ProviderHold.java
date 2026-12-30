package ma.marocsphere.modules.bookings.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Time a provider keeps for something else than a booking (D-213): nobody books them then. */
@Document(Collections.PROVIDER_HOLDS)
public record ProviderHold(
		/** What it is for: a departure's id. */
		@Id String id, ProviderType providerType, @Field(targetType = FieldType.OBJECT_ID) String providerId,
		Instant startAt, Instant endAt) {
}
