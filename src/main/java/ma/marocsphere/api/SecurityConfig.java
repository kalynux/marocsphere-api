package ma.marocsphere.api;

import java.util.List;

import jakarta.servlet.DispatcherType;
import ma.marocsphere.config.CorsProperties;
import ma.marocsphere.core.auth.JwtService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Who may call what. The API is grouped by audience (see {@code ENDPOINT-INVENTORY.md},
 * "New API conventions"), so the first line of defence is one rule per URL prefix:
 *
 * <pre>
 *   /api/health/**, /api/public/**, /api/auth/**  anyone
 *   /api/account/**                              any signed-in user
 *   /api/client/**                               CLIENT
 *   /api/artisan/**                              ARTISAN
 *   /api/guide/**                                GUIDE
 *   /api/support/**                              SUPPORT
 *   /api/admin/**                                ADMIN or ADMIN_DATA (ADMIN-only actions add
 *                                                @PreAuthorize("hasRole('ADMIN')") on the method)
 *   anything else                                refused
 * </pre>
 *
 * Every controller ALSO puts its role on the class ({@code @PreAuthorize("hasRole('CLIENT')")}),
 * like wi-mall's {@code requireRole} on a router: two checks, so a controller placed under the
 * wrong prefix is still protected.
 *
 * <p>Stateless: no session, no cookie, no CSRF token. Each request carries its JWT in
 * {@code Authorization: Bearer <token>}.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@ConditionalOnWebApplication
public class SecurityConfig {

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, SecurityErrorHandlers handlers) throws Exception {
		http
			.csrf(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.cors(cors -> {
			})
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				// Errors forwarded to /error must render, whoever the caller is.
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers("/api/health/**", "/api/public/**", "/api/auth/**").permitAll()
				.requestMatchers("/api/account/**").authenticated()
				.requestMatchers("/api/client/**").hasRole("CLIENT")
				.requestMatchers("/api/artisan/**").hasRole("ARTISAN")
				.requestMatchers("/api/guide/**").hasRole("GUIDE")
				.requestMatchers("/api/support/**").hasRole("SUPPORT")
				.requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "ADMIN_DATA")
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
	 * Public and health routes ignore any token sent with them. Otherwise a visitor whose stored
	 * token has expired would get 401 while just browsing the public marketplace.
	 */
	static BearerTokenResolver bearerTokenResolver() {
		DefaultBearerTokenResolver header = new DefaultBearerTokenResolver();
		return request -> {
			String path = request.getRequestURI().substring(request.getContextPath().length());
			if (path.startsWith("/api/public/") || path.startsWith("/api/health/")) {
				return null;
			}
			return header.resolve(request);
		};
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
		config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept-Language", RequestIdFilter.HEADER));
		config.setExposedHeaders(List.of(RequestIdFilter.HEADER));
		config.setMaxAge(3600L);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}
}
