package ma.marocsphere.core.ai;

import ma.marocsphere.config.AiProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/** Picks the {@link AiClient} that {@code AI_PROVIDER} names (3.9). */
@Configuration
public class AiConfig {

	@Bean
	AiClient aiClient(AiProperties props, ObjectMapper json) {
		return switch (props.provider()) {
			case FAKE -> new FakeAiClient(json);
			case N8N -> new N8nAiClient(props, json);
			case NONE -> new NoAiClient();
		};
	}
}
