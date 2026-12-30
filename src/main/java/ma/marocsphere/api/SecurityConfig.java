package ma.marocsphere.api;

import java.util.List;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.config.CorsProperties;
import ma.marocsphere.core.auth.JwtService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Who may call what. The API is grouped by audience (see {@code ENDPOINT-INVENTORY.md},
 * "New API conventions"), so the first line of defence is one rule per URL prefix:
 *
 * <pre>
 *   /api/health/**, /api/public/**, /api/auth/**  anyone
 *   /api/webhooks/**                             anyone; each webhook checks its own signature
 *   /api/account/**                              any signed-in user
 *   /api/client/**                               CLIENT
 *   /api/artisan/**                              ARTISAN
 *   /api/guide/**                                GUIDE
 *   /api/support/**                              SUPPORT
 *   /api/admin/**                                staff: DEVELOPER, SUPER_ADMIN, ADMIN, ADMIN_DATA,
 *                                                SUPPORT. Each route then needs its permission
 *                                                (@RequiresPermission, checked with the person's
 *                                                matrix by PermissionInterceptor, 3.10, D-64).
 *   anything else                                refused
 * </pre>
 *
 * Every controller ALSO puts its role on the class ({@code @PreAuthorize("hasRole('CLIENT')")},
 * {@code @StaffOnly} under {@code /api/admin}),
 * like wi-mall's {@code requireRole} on a router: two checks, so a controller placed under the
 * wrong prefix is still protected.
 *
 * <p>Stateless: no server session. Each request carries its JWT, either in the httpOnly
 * {@code ms_session} cookie set by login (the browsers, D-40) or in
 * {@code Authorization: Bearer <token>} (tests, tools); the header wins when both are sent.
 *
 * <p>No CSRF token, as in jovi-mall: the cookie is {@code SameSite=Lax}, so another site's form
 * or script never sends it on a POST / PUT / PATCH / DELETE, and every write endpoint takes a
 * JSON body, which a cross-origin page can only send after a CORS preflight we refuse.
 *
 * <p>What every answer tells the browser (launch plan P5.1, D-95): Spring's own headers, plus {@link #ANSWERS_LOAD_NOTHING}.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@ConditionalOnWebApplication
public class SecurityConfig {

	/** An answer is data, never a page: opened as one, it loads nothing, sends nothing and shows in no frame. */
	static final String ANSWERS_LOAD_NOTHING =
			"default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, SecurityErrorHandlers handlers) throws Exception {
		http
			.csrf(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.cors(cors -> {
			})
			.headers(h -> h
				.contentSecurityPolicy(csp -> csp.policyDirectives(ANSWERS_LOAD_NOTHING))
				.referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER))
				// Traefik sends it, for the time the stack asks for (HSTS_SECONDS, deploy/README.md).
				.httpStrictTransportSecurity(HeadersConfigurer.HstsConfig::disable))
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				// Errors forwarded to /error must render, whoever the caller is.
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers("/api/health/**", "/api/public/**", "/api/auth/**", "/api/webhooks/**").permitAll()
				.requestMatchers("/api/account/**").authenticated()
				.requestMatchers("/api/client/**").hasRole("CLIENT")
				.requestMatchers("/api/artisan/**").hasRole("ARTISAN")
				.requestMatchers("/api/guide/**").hasRole("GUIDE")
				.requestMatchers("/api/support/**").hasRole("SUPPORT")
				.requestMatchers("/api/admin/**").hasAnyRole("DEVELOPER", "SUPER_ADMIN", "ADMIN", "ADMIN_DATA", "SUPPORT")
				.anyRequest().denyAll())
			.oauth2ResourceServer(rs -> rs
				.bearerTokenResolver(bearerTokenResolver())
				.jwt(jwt -> jwt.jwtAuthenticationConverter(roleFromClaim()))
				.authenticationEntryPoint(handlers)
				.accessDeniedHandler(handlers))
			.exceptionHandling(e -> e.authenticationEntryPoint(handlers).accessDeniedHandler(handlers));
		return http.build();
	}

	/**
	 * Where the token is read from: the {@code Authorization} header, else the session cookie.
	 *
	 * <p>Public, health, auth and webhook routes ignore any token sent with them. Otherwise a visitor
	 * whose cookie has expired would get 401 while browsing the public marketplace, or could not
	 * even sign in again. Logout reads its token itself.
	 */
	static BearerTokenResolver bearerTokenResolver() {
		DefaultBearerTokenResolver header = new DefaultBearerTokenResolver();
		return request -> {
			String path = request.getRequestURI().substring(request.getContextPath().length());
			if (path.startsWith("/api/public/") || path.startsWith("/api/health/") || path.startsWith("/api/auth/")
					|| path.startsWith("/api/webhooks/")) {
				return null;
			}
			String fromHeader = header.resolve(request);
			return fromHeader != null ? fromHeader : sessionCookie(request);
		};
	}

	/** The session cookie's value, or null. */
	public static String sessionCookie(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return null;
		}
		for (Cookie cookie : cookies) {
			if (AuthCookieProperties.NAME.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
				return cookie.getValue();
			}
		}
		return null;
	}

	/** Maps the token's {@code role} claim to the authority {@code ROLE_<role>}. */
	static JwtAuthenticationConverter roleFromClaim() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName(JwtService.ROLE_CLAIM);
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(CorsProperties props) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(props.allowedOrigins());
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept-Language", RequestIdFilter.HEADER, "X-Partner-Key"));
		config.setExposedHeaders(List.of(RequestIdFilter.HEADER, HttpHeaders.RETRY_AFTER));
		// The browsers send the session cookie (fetch `credentials: 'include'`). Only with an
		// exact origin list: the allowed origins never contain "*".
		config.setAllowCredentials(true);
		config.setMaxAge(3600L);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}
}
