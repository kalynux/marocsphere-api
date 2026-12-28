package ma.marocsphere.core.reminders;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A reminder that was sent: {@code id} is what it was about, made of ids only ({@code booking-answer:<id>}). */
@Document(Collections.REMINDERS)
record Reminder(@Id String id, Instant sentAt) {
}
