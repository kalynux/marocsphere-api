package ma.marocsphere.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A mail server for the tests: speaks enough SMTP to take a mail, or to refuse it as a real one
 * does. Answers are set per command: {@code answer("RCPT", "550 5.1.1 No such user")}.
 */
public final class TestSmtpServer implements AutoCloseable {

	private final ServerSocket socket;
	private final List<String> mails = new CopyOnWriteArrayList<>();
	private final List<String> commands = new CopyOnWriteArrayList<>();
	private final Map<String, String> answers = new ConcurrentHashMap<>();

	public TestSmtpServer() throws IOException {
		socket = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
		Thread.ofVirtual().start(this::accept);
	}

	public int port() {
		return socket.getLocalPort();
	}

	/** The next answers to {@code EHLO}, {@code AUTH}, {@code MAIL}, {@code RCPT} or {@code BODY} (the end of a mail). */
	public void answer(String command, String line) {
		answers.put(command, line);
	}

	/** The mails accepted, headers and body as received. */
	public List<String> mails() {
		return mails;
	}

	public List<String> commands() {
		return commands;
	}

	private void accept() {
		while (!socket.isClosed()) {
			try (Socket client = socket.accept()) {
				talk(client);
			}
			catch (IOException ex) {
				// The client left, or the test is over.
			}
		}
	}

	private void talk(Socket client) throws IOException {
		BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
		OutputStream out = client.getOutputStream();
		say(out, "220 test");
		for (String line = in.readLine(); line != null; line = in.readLine()) {
			commands.add(line);
			String command = line.split("[ :]", 2)[0].toUpperCase();
			switch (command) {
				case "EHLO" -> say(out, answers.getOrDefault("EHLO", "250-test\r\n250 AUTH PLAIN LOGIN"));
				case "AUTH" -> say(out, answers.getOrDefault("AUTH", "235 2.7.0 Accepted"));
				case "MAIL" -> say(out, answers.getOrDefault("MAIL", "250 2.1.0 OK"));
				case "RCPT" -> say(out, answers.getOrDefault("RCPT", "250 2.1.5 OK"));
				case "DATA" -> {
					say(out, "354 Go ahead");
					StringBuilder mail = new StringBuilder();
					for (String l = in.readLine(); l != null && !l.equals("."); l = in.readLine()) {
						mail.append(l).append("\n");
					}
					String answer = answers.getOrDefault("BODY", "250 2.0.0 OK");
					if (answer.startsWith("250")) {
						mails.add(mail.toString());
					}
					say(out, answer);
				}
				case "QUIT" -> {
					say(out, "221 Bye");
					return;
				}
				default -> say(out, "250 OK");
			}
		}
	}

	private static void say(OutputStream out, String line) throws IOException {
		out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
		out.flush();
	}

	@Override
	public void close() throws IOException {
		socket.close();
	}
}
