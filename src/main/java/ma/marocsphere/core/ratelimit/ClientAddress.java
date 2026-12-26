package ma.marocsphere.core.ratelimit;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The internet address of the visitor behind a request (D-82). The API is only reached through the
 * proxy (Traefik), which adds the address it saw at the end of {@code X-Forwarded-For}. That header
 * is read only when the request comes from a private address, and only its last entry: the ones
 * before are whatever the visitor sent.
 */
public final class ClientAddress {

	private static final Logger log = LoggerFactory.getLogger(ClientAddress.class);
	private static final AtomicBoolean warned = new AtomicBoolean();

	/** Digits and separators only, so parsing one never asks a name server. */
	private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
	private static final Pattern IPV6 = Pattern.compile("[0-9a-fA-F:.]*:[0-9a-fA-F:.]*");

	private ClientAddress() {
	}

	/**
	 * Empty when the request names no visitor: the site's own server reading for everybody over the private
	 * network, a laptop without a proxy, or a proxy that only sees a private address itself. Counting
	 * those as one visitor would stop the site for all of them.
	 */
	public static Optional<String> of(HttpServletRequest request) {
		Optional<InetAddress> caller = parse(request.getRemoteAddr());
		if (caller.isPresent() && !isPrivate(caller.get())) {
			return caller.map(ClientAddress::network);
		}
		List<String> forwarded = Collections.list(request.getHeaders("X-Forwarded-For"))
			.stream()
			.flatMap(h -> Arrays.stream(h.split(",")))
			.map(String::trim)
			.toList();
		if (forwarded.isEmpty()) {
			return Optional.empty();
		}
		Optional<InetAddress> visitor = parse(forwarded.getLast()).filter(a -> !isPrivate(a));
		if (visitor.isEmpty() && !warned.getAndSet(true)) {
			log.warn("The proxy does not pass on the visitors' public addresses: the limits by internet address do "
					+ "not apply to them (deploy/README.md, \"Limits against abuse\"). Said once per start.");
		}
		return visitor.map(ClientAddress::network);
	}

	/** An IPv6 visitor has a whole /64 network to choose addresses from: it counts as one. */
	private static String network(InetAddress address) {
		if (!(address instanceof Inet6Address)) {
			return address.getHostAddress();
		}
		byte[] bytes = address.getAddress();
		Arrays.fill(bytes, 8, 16, (byte) 0);
		try {
			return InetAddress.getByAddress(bytes).getHostAddress() + "/64";
		}
		catch (UnknownHostException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean isPrivate(InetAddress a) {
		return a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || a.isAnyLocalAddress()
				// fc00::/7, the private IPv6 networks Docker uses
				|| a instanceof Inet6Address && (a.getAddress()[0] & 0xfe) == 0xfc;
	}

	private static Optional<InetAddress> parse(String text) {
		if (text == null || !IPV4.matcher(text).matches() && !IPV6.matcher(text).matches()) {
			return Optional.empty();
		}
		try {
			return Optional.of(InetAddress.getByName(text));
		}
		catch (UnknownHostException notAnAddress) {
			return Optional.empty();
		}
	}
}
