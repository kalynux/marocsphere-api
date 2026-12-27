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
	public volatile boolean acceptsKey = true;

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
			String text = new String(body, StandardCharsets.UTF_8);
			// GlitchTip 7.0.3: 200 for an empty envelope, 403 for a key or a project it does not know.
			if (acceptsKey && !text.strip().equals("{}")) {
				events.add(text);
			}
			answer(exchange, acceptsKey ? 200 : 403);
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
		acceptsKey = true;
	}
}
