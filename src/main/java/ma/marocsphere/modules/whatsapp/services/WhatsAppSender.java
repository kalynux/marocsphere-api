package ma.marocsphere.modules.whatsapp.services;

import java.time.Duration;
import java.util.Map;

import ma.marocsphere.config.WhatsAppProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Sends one text through WAHA. Only {@link WhatsAppService} calls it, to answer. */
@Component
@ConditionalOnProperty(name = "marocsphere.whatsapp.enabled", havingValue = "true")
public class WhatsAppSender {

	private final RestClient http;
	private final String session;

	public WhatsAppSender(WhatsAppProperties props) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(5));
		factory.setReadTimeout(Duration.ofSeconds(20));
		this.http = RestClient.builder().requestFactory(factory).baseUrl(props.url()).defaultHeader("X-Api-Key", props.apiKey()).build();
		this.session = props.session();
	}

	public void send(String chatId, String text) {
		http.post()
			.uri("/api/sendText")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("session", session, "chatId", chatId, "text", text))
			.retrieve()
			.toBodilessEntity();
	}
}
