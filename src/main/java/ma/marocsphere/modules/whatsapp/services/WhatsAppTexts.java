package ma.marocsphere.modules.whatsapp.services;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import ma.marocsphere.modules.assistant.dto.AssistantDtos;

/** The assistant's words, as WhatsApp shows them, and the few fixed ones. */
final class WhatsAppTexts {

	enum Command {
		STOP, HUMAN, START
	}

	static final int MAX = 3_500;

	private static final int MAX_LINKS = 3;

	private static final Map<Command, Set<String>> COMMANDS = Map.of(
			Command.STOP, Set.of("stop", "arret", "arrêt", "arrêter", "توقف", "قف"),
			Command.HUMAN, Set.of("humain", "human", "conseiller", "agent", "إنسان", "انسان", "شخص"),
			Command.START, Set.of("start", "reprendre", "ابدأ"));

	/** A partner's public code: HOTE-MARRAKECH-001. */
	private static final Pattern CODE = Pattern.compile("\\b[A-Z]{3,4}-[A-Z]{2,20}-[0-9]{3,4}\\b");

	private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");

	private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6}\\s+(.+)$");

	private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)");

	private static final Map<String, String> PATHS = Map.of("LANDMARK", "/landmarks/", "EXPERIENCE", "/experiences/", "ARTISAN",
			"/artisans/", "GUIDE", "/guides/", "COOPERATIVE", "/cooperatives/", "DEPARTURE", "/departures/", "TRAVEL_GROUP",
			"/community/travel/", "PASSPORT", "/passport/");

	private static final Map<String, String> PAGES = Map.of("DEPARTURES", "/departures", "TRAVEL_GROUPS", "/community/travel",
			"COOPERATIVES", "/cooperatives", "PARTNERS", "/work-with-us", "COMMUNITY", "/community");

	private WhatsAppTexts() {
	}

	/** Only when the message is that word alone: "stop at the workshop" is a question. */
	static Command command(String body) {
		String word = body.strip().toLowerCase(Locale.ROOT).replaceAll("[.!\"'«»]", "").strip();
		return COMMANDS.entrySet().stream().filter(e -> e.getValue().contains(word)).map(Map.Entry::getKey).findFirst().orElse(null);
	}

	static String partnerCode(String body) {
		Matcher m = CODE.matcher(body);
		return m.find() ? m.group() : null;
	}

	/** {@code code}: who sent this person, kept in the link of a departure. */
	static String answer(String reply, List<AssistantDtos.LinkView> links, String site, String code) {
		String text = LINK.matcher(HEADING.matcher(BOLD.matcher(reply).replaceAll("*$1*")).replaceAll("*$1*")).replaceAll("$1 : $2");
		String addresses = links.stream()
			.map(l -> address(l, site, code))
			.filter(a -> a != null)
			.limit(MAX_LINKS)
			.collect(Collectors.joining("\n"));
		int room = MAX - addresses.length();
		String cut = text.length() <= room ? text : text.substring(0, room).strip() + "…";
		return addresses.isEmpty() ? cut : cut + "\n\n" + addresses;
	}

	private static String address(AssistantDtos.LinkView l, String site, String code) {
		if ("PAGE".equals(l.kind())) {
			return PAGES.containsKey(l.refId()) ? site + PAGES.get(l.refId()) : null;
		}
		if (!PATHS.containsKey(l.kind())) {
			return null;
		}
		String via = code != null && "DEPARTURE".equals(l.kind()) ? "?via=" + code : "";
		return (l.name() == null ? "" : l.name() + "\n") + site + PATHS.get(l.kind()) + l.refId() + via;
	}

	/** Below the first answer: what is speaking, and how to leave it. */
	static String introduction(String question) {
		return arabic(question)
				? "—\nأنا فاطمة، مساعدة آلية (ذكاء اصطناعي) لدى MarocSphere. اكتب «إنسان» للتحدث مع الفريق، أو «توقف» لإنهاء الردود."
				: "—\nJe suis Fatima, l’assistante automatique (IA) de MarocSphere. Écrivez HUMAIN pour parler à l’équipe, STOP pour ne plus recevoir de réponse.\n"
						+ "I am Fatima, MarocSphere’s automatic assistant (AI). Write HUMAN to talk to the team, STOP for no more answers.";
	}

	static String confirmation(Command command, String body) {
		boolean arabic = arabic(body);
		return switch (command) {
			case STOP -> arabic ? "حسنا، لن أجيب بعد الآن. اكتب «ابدأ» للعودة."
					: "C’est noté, je ne réponds plus. Écrivez START pour reprendre.\nUnderstood, no more answers. Write START to come back.";
			case HUMAN -> arabic ? "سيجيبك شخص من الفريق هنا."
					: "Une personne de l’équipe vous répondra ici.\nSomeone from the team will answer you here.";
			case START -> arabic ? "مرحبا بك من جديد. كيف أساعدك؟" : "Me revoilà. Comment puis-je vous aider ?\nI am back. How can I help?";
		};
	}

	static String textOnly() {
		return "Je ne lis que les messages écrits. Pouvez-vous écrire votre question ?\nI only read written messages. Could you write your question?";
	}

	static String unavailable(String question) {
		return arabic(question) ? "لا أستطيع الإجابة الآن. اكتب «إنسان» للتحدث مع الفريق."
				: "Je ne peux pas répondre maintenant. Écrivez HUMAIN pour parler à l’équipe.\nI cannot answer now. Write HUMAN to talk to the team.";
	}

	private static boolean arabic(String text) {
		return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.ARABIC);
	}
}
