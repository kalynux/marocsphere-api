package ma.marocsphere.config;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * MongoDB client settings. The connection string comes from {@code MONGO_URI}.
 *
 * <ul>
 *   <li>The driver waits 30 s by default to find a server. That would make
 *       {@code /api/health/ready} hang for 30 s when Mongo is down; 5 s answers "not ready"
 *       quickly instead.</li>
 *   <li><b>Auditing</b> fills {@code @CreatedDate createdAt} / {@code @LastModifiedDate updatedAt}
 *       on every document (ADR-001 D-1).</li>
 *   <li><b>Transactions</b>: {@code @Transactional} writes several documents all-or-nothing
 *       (a sign-up: user + profile + maybe a new cooperative). This needs the replica set, which
 *       is why dev, tests and production all run {@code rs0}.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableMongoAuditing
public class MongoConfig {

	@Bean
	MongoClientSettingsBuilderCustomizer serverSelectionTimeout() {
		return builder -> builder.applyToClusterSettings(c -> c.serverSelectionTimeout(5, TimeUnit.SECONDS));
	}

	@Bean
	MongoTransactionManager transactionManager(MongoDatabaseFactory factory) {
		return new MongoTransactionManager(factory);
	}
}
