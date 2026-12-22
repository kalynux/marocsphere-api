package ma.marocsphere.config;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MongoDB client settings. The connection string comes from {@code MONGO_URI}.
 *
 * <p>The driver waits 30 s by default to find a server. That would make {@code /api/health/ready}
 * hang for 30 s when Mongo is down; 5 s answers "not ready" quickly instead.
 */
@Configuration(proxyBeanMethods = false)
public class MongoConfig {

	@Bean
	MongoClientSettingsBuilderCustomizer serverSelectionTimeout() {
		return builder -> builder.applyToClusterSettings(c -> c.serverSelectionTimeout(5, TimeUnit.SECONDS));
	}
}
