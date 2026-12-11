package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Cada uso renueva los 7 días de la sesión, en el servidor y en la cookie (T-13, RF-03, RNF-01).
 * Aquí la cookie está configurada como en producción (COOKIE_SECURE=true).
 * Usa un esquema propio de la base de pruebas, que se borra al terminar.
 */
@SpringBootTest(properties = "COOKIE_SECURE=true")
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
class RenovacionDeSesionTest {

	private static final String ESQUEMA = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	private static final String CORREO = "admin.prueba@ejemplo.pe";

	private static final String CONTRASENA = "ClaveFicticia2026";

	private static final long SIETE_DIAS = Duration.ofDays(7).toMillis();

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

	/** Páginas, recursos y errores: todo cuenta como uso. */
	@ParameterizedTest(name = "GET {0}")
	@ValueSource(strings = { "/contactos", "/login", "/css/app.css", "/no-existe" })
	void conSesionCadaRespuestaReenviaLaCookie(String ruta) throws Exception {
		Cookie sesion = iniciarSesion();

		List<String> cookies = mvc.perform(get(ruta).cookie(sesion))
				.andReturn()
				.getResponse()
				.getHeaders("Set-Cookie");

		assertThat(cookies).singleElement().asString()
				.startsWith("SESSION=" + sesion.getValue() + ";")
				.contains("Max-Age=604800", "HttpOnly", "SameSite=Lax", "Secure");
	}

	@Test
	void sinSesionIniciadaNoSeReenviaLaCookie() throws Exception {
		// El formulario de login crea una sesión anónima para guardar el token CSRF
		Cookie anonima = mvc.perform(get("/login")).andReturn().getResponse().getCookie("SESSION");

		assertThat(mvc.perform(get("/login").cookie(anonima))
				.andReturn()
				.getResponse()
				.getHeaders("Set-Cookie"))
				.isEmpty();
	}

	/** Caso de la spec: quien usa el sistema el día 6 tiene otros 7 días. */
	@ParameterizedTest(name = "GET {0}")
	@ValueSource(strings = { "/contactos", "/css/app.css" })
	void usarElSistemaElDia6RenuevaElPlazoEnElServidor(String ruta) throws Exception {
		Cookie sesion = iniciarSesion();
		long haceSeisDias = System.currentTimeMillis() - Duration.ofDays(6).toMillis();
		jdbc.update("update spring_session set last_access_time = ?, expiry_time = ? where principal_name = ?",
				haceSeisDias, haceSeisDias + SIETE_DIAS, CORREO);
		long antes = System.currentTimeMillis();

		mvc.perform(get(ruta).cookie(sesion))
				.andExpect(status().isOk());

		assertThat(jdbc.queryForObject("select max(expiry_time) from spring_session where principal_name = ?",
				Long.class, CORREO))
				.isGreaterThanOrEqualTo(antes + SIETE_DIAS);
	}

	private Cookie iniciarSesion() throws Exception {
		jdbc.update("delete from spring_session");
		Cookie sesion = mvc.perform(formLogin("/login").user(CORREO).password(CONTRASENA))
				.andReturn()
				.getResponse()
				.getCookie("SESSION");
		assertThat(sesion).isNotNull();
		return sesion;
	}

}
