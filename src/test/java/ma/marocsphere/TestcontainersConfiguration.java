package ma.marocsphere;

import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts a real MongoDB (single-node replica set, like production's rs0) in Docker for the
 * tests, and points the app at it. Needs Docker running.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	MongoDBContainer mongoDbContainer() {
		// A replica set, or transactions (sign-up, account closure) are refused.
		// In memory: every test drops and rebuilds the database, and on a disk that is most of its time.
		// No history: MongoDB would keep every dropped collection open for minutes, and the whole suite reached
		// its limit of 65,536 open files.
		return new MongoDBContainer(DockerImageName.parse("mongo:8.0")).withReplicaSet()
			.withCommand("--replSet", "docker-rs", "--setParameter", "minSnapshotHistoryWindowInSeconds=0")
			.withTmpFs(Map.of("/data/db", "rw"));
	}
}
