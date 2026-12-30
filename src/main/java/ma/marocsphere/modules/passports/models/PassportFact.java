package ma.marocsphere.modules.passports.models;

import java.time.LocalDate;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One thing known about an object. {@code declaredOn}: the day its artisan told it. {@code verifiedOn}: the day someone of
 * the team saw it themselves, null when nobody did; {@code verifiedBy}: who.
 */
public record PassportFact(Kind kind, String value, LocalDate declaredOn, LocalDate verifiedOn,
		@Field(targetType = FieldType.OBJECT_ID) String verifiedBy) {

	/** In the order of the page. */
	public enum Kind {
		MAKER, PLACE, MATERIAL, TECHNIQUE, WORK_TIME
	}
}
