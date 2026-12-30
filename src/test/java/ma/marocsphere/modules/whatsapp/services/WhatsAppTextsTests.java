package ma.marocsphere.modules.whatsapp.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import ma.marocsphere.modules.assistant.dto.AssistantDtos;
import org.junit.jupiter.api.Test;

class WhatsAppTextsTests {

	@Test
	void theLinksCarryTheCodeOfWhoSentThemAndTheWordsAreShownAsWhatsAppDoes() {
		String text = WhatsAppTexts.answer("## Safi\nUn **départ** vous attend.",
				List.of(new AssistantDtos.LinkView("DEPARTURE", "5eed", "Les potiers", "Safi", null),
						new AssistantDtos.LinkView("PAGE", "BOOKINGS", null, null, null)),
				"https://site.test", "HOTE-SAFI-001");
		assertThat(text).isEqualTo("*Safi*\nUn *départ* vous attend.\n\nLes potiers\nhttps://site.test/departures/5eed?via=HOTE-SAFI-001");
		assertThat(WhatsAppTexts.answer("a".repeat(5_000), List.of(), "https://site.test", null)).hasSizeLessThanOrEqualTo(WhatsAppTexts.MAX + 1);
	}

	@Test
	void aCommandIsAWordAlone() {
		assertThat(WhatsAppTexts.command(" STOP. ")).isEqualTo(WhatsAppTexts.Command.STOP);
		assertThat(WhatsAppTexts.command("توقف")).isEqualTo(WhatsAppTexts.Command.STOP);
		assertThat(WhatsAppTexts.command("Where does the bus stop?")).isNull();
		assertThat(WhatsAppTexts.partnerCode("Bonjour, HOTE-MARRAKECH-001 m’envoie")).isEqualTo("HOTE-MARRAKECH-001");
	}
}
