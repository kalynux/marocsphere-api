package ma.marocsphere.modules.mail.mailers;

/** A mail ready to leave. {@code id} is its id in the outbox, the same at every attempt. */
public record OutgoingMail(String id, String to, String subject, String html, String text) {
}
