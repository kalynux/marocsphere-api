package ma.marocsphere.support;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** Stands in for GlitchTip and for Better Stack's heartbeat address, over real HTTP. */
public class MonitoringStandIn {

	private final HttpServer server;

	/** What was sent, as text: one entry per event. */
	public final List<String> events = new CopyOnWriteArrayList<>();
	public final AtomicInteger heartbeats = new AtomicInteger();
	public volatile boolean healthy = true;

	public MonitoringStandIn() {
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		server.createContext("/api/1/envelope/", exchange -> {
			byte[] body = exchange.getRequestBody().readAllBytes();
			if ("gzip".equals(exchange.getRequestHeaders().getFirst("Content-Encoding"))) {
				body = new GZIPInputStream(new ByteArrayInputStream(body)).readAllBytes();
			}
			events.add(new String(body, StandardCharsets.UTF_8));
			answer(exchange, 200);
		});
		server.createContext("/_health/full/", exchange -> answer(exchange, healthy ? 200 : 503));
		server.createContext("/heartbeat", exchange -> {
			heartbeats.incrementAndGet();
			answer(exchange, 200);
		});
		server.start();
	}

	private static void answer(HttpExchange exchange, int status) throws IOException {
		byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, body.length);
		exchange.getResponseBody().write(body);
		exchange.close();
	}

	public String dsn() {
		return "http://testkey@127.0.0.1:" + server.getAddress().getPort() + "/1";
	}

	public String heartbeatUrl() {
		return "http://127.0.0.1:" + server.getAddress().getPort() + "/heartbeat";
	}

	public void reset() {
		events.clear();
		heartbeats.set(0);
		healthy = true;
	}
}
