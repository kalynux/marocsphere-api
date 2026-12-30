package ma.marocsphere.modules.whatsapp.models;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One person's conversation (D-217). The id is a fingerprint of their number, which is never kept. Changed by atomic
 * updates only.
 *
 * @param seen the last messages read, so that one told twice is answered once
 * @param turns the last exchanges, oldest first
 * @param partnerCode who sent them: their code is in the links
 * @param quietUntil a person of the team answers: the assistant says nothing before then
 * @param stoppedAt they asked for no more answers
 * @param toldToWrite they know that only written messages are read
 * @param expiresAt when MongoDB erases it
 */
@Document(Collections.WHATSAPP_CHATS)
public record WhatsAppChat(@Id String id, List<String> seen, List<Turn> turns, String partnerCode, Instant quietUntil,
		Instant stoppedAt, Boolean toldToWrite, Instant expiresAt) {

	public record Turn(String role, String content, Instant at) {
	}
}
