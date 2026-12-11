package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Una sesión sin uso más allá del plazo deja de valer (T-13, RF-03).
 * El plazo se reduce a 2 segundos, y la cookie está configurada como en local (COOKIE_SECURE=false).
 * Usa un esquema propio de la base de pruebas, que se borra al terminar.
 */
@SpringBootTest(properties = { "spring.session.timeout=2s", "COOKIE_SECURE=false" })
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
class SesionVencidaTest {

	private static final String ESQUEMA = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	private static final String CORREO = "admin.prueba@ejemplo.pe";

	private static final String CONTRASENA = "ClaveFicticia2026";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@DynamicPropertySource
	static void esquemaPropio(DynamicPropertyRegistry propiedades) {
		propiedades.add("spring.datasource.hikari.schema", () -> ESQUEMA);
		propiedades.add("spring.datasource.hikari.connection-init-sql", () -> "create schema if not exists " + ESQUEMA);
		propiedades.add("app.admin.contrasena", () -> CONTRASENA);
	}

	@AfterAll
	void borrarElEsquema() {
		jdbc.execute("drop schema if exists " + ESQUEMA + " cascade");
	}

	@Test
	void pasadoElPlazoSinUsoPideIniciarSesion() throws Exception {
		Cookie sesion = iniciarSesion();
		mvc.perform(get("/contactos").cookie(sesion))
				.andExpect(status().isOk());

		Thread.sleep(Duration.ofSeconds(3));

		mvc.perform(get("/contactos").cookie(sesion))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void sinCookieSecureLaCookieSirveTambienPorHttp() throws Exception {
		assertThat(mvc.perform(formLogin("/login").user(CORREO).password(CONTRASENA))
				.andReturn()
				.getResponse()
				.getHeader("Set-Cookie"))
				.contains("HttpOnly", "SameSite=Lax")
				.doesNotContain("Secure");
	}

	private Cookie iniciarSesion() throws Exception {
		Cookie sesion = mvc.perform(formLogin("/login").user(CORREO).password(CONTRASENA))
				.andReturn()
				.getResponse()
				.getCookie("SESSION");
		assertThat(sesion).isNotNull();
		return sesion;
	}

}
