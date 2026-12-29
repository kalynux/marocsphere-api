package ma.marocsphere.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.marocsphere.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** What every answer tells the browser (launch plan P5.1, D-95). An image and a label: ProductImageTests, OrderTests. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class SecurityHeadersTests {

	@Autowired
	MockMvc mvc;

	private static void carriesTheHeaders(ResultActions answer) throws Exception {
		answer
			.andExpect(header().string("Content-Security-Policy",
					"default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"))
			.andExpect(header().string("Referrer-Policy", "no-referrer"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("X-Frame-Options", "DENY"));
	}

	@Test
	void aSuccess() throws Exception {
		carriesTheHeaders(mvc.perform(get("/api/health/live")).andExpect(status().isOk()));
	}

	@Test
	void everyKindOfError() throws Exception {
		carriesTheHeaders(mvc.perform(post("/api/public/_test/echo").contentType(MediaType.APPLICATION_JSON).content("{nope"))
			.andExpect(status().isBadRequest()));
		carriesTheHeaders(mvc.perform(get("/api/client/_test/me")).andExpect(status().isUnauthorized()));
		carriesTheHeaders(mvc.perform(options("/api/client/_test/me")
			.header("Origin", "https://evil.example")
			.header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden()));
		carriesTheHeaders(mvc.perform(get("/api/public/does-not-exist")).andExpect(status().isNotFound()));
		carriesTheHeaders(mvc.perform(get("/api/public/_test/boom")).andExpect(status().isInternalServerError()));
	}

	/** Traefik sends it, with the time the stack asks for: a second one from here would contradict it. */
	@Test
	void strictTransportSecurityIsLeftToTraefik() throws Exception {
		mvc.perform(get("/api/health/live").secure(true))
			.andExpect(status().isOk())
			.andExpect(header().doesNotExist("Strict-Transport-Security"));
	}
}
