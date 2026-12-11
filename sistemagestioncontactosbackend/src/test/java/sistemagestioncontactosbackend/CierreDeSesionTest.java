package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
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
import org.springframework.test.web.servlet.MvcResult;

/**
 * Cierre de sesión (T-11, RF-04).
 * Usa un esquema propio y vacío de la base de pruebas, para que el administrador
 * inicial se cree al arrancar. El esquema se borra al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
class CierreDeSesionTest {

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
	void laPaginaConSesionTieneElBotonCerrarSesion() throws Exception {
		mvc.perform(get("/contactos").cookie(iniciarSesion()))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("action=\"/logout\" method=\"post\""),
						containsString("name=\"_csrf\""),
						containsString("Cerrar sesión"))));
	}

	@Test
	void cerrarSesionLlevaAlLoginYBorraLaSesionYLaCookie() throws Exception {
		Cookie sesion = iniciarSesion();
		assertThat(filasDe(sesion)).isOne();

		MvcResult salida = mvc.perform(post("/logout").cookie(sesion).with(csrf()))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login?salir"))
				.andReturn();

		assertThat(filasDe(sesion)).isZero();
		assertThat(Arrays.stream(salida.getResponse().getCookies())
				.filter(cookie -> cookie.getName().equals("SESSION")))
				.isNotEmpty()
				.allSatisfy(cookie -> assertThat(cookie.getMaxAge()).isZero());
		mvc.perform(get("/login?salir"))
				.andExpect(status().isOk());
	}

	@Test
	void laCookieViejaYaNoDaAcceso() throws Exception {
		Cookie sesion = iniciarSesion();
		mvc.perform(post("/logout").cookie(sesion).with(csrf()));

		mvc.perform(get("/contactos").cookie(sesion))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void cerrarSesionNoCierraLasDeOtrosEquipos() throws Exception {
		Cookie sesion = iniciarSesion();
		Cookie otroEquipo = iniciarSesion();

		mvc.perform(post("/logout").cookie(sesion).with(csrf()));

		mvc.perform(get("/contactos").cookie(otroEquipo))
				.andExpect(status().isOk());
	}

	/** Sin guardar copia de la página, el botón "Atrás" tiene que volver a pedirla al servidor. */
	@Test
	void elNavegadorNoGuardaCopiaDeLasPaginasConSesion() throws Exception {
		mvc.perform(get("/contactos").cookie(iniciarSesion()))
				.andExpect(header().string("Cache-Control", containsString("no-store")));
	}

	@Test
	void sinTokenCsrfNoSeCierraLaSesion() throws Exception {
		Cookie sesion = iniciarSesion();

		mvc.perform(post("/logout").cookie(sesion))
				.andExpect(status().isForbidden());

		assertThat(filasDe(sesion)).isOne();
	}

	/** Un enlace o una imagen de otra web no puede cerrar la sesión. */
	@Test
	void abrirLaRutaDeSalidaConGetNoCierraLaSesion() throws Exception {
		Cookie sesion = iniciarSesion();

		mvc.perform(get("/logout").cookie(sesion));

		mvc.perform(get("/contactos").cookie(sesion))
				.andExpect(status().isOk());
	}

	private Cookie iniciarSesion() throws Exception {
		Cookie sesion = mvc.perform(formLogin("/login").user(CORREO).password(CONTRASENA))
				.andExpect(redirectedUrl("/contactos"))
				.andReturn()
				.getResponse()
				.getCookie("SESSION");
		assertThat(sesion).isNotNull();
		return sesion;
	}

	/** La cookie lleva el identificador de la sesión en Base64. */
	private int filasDe(Cookie sesion) {
		String id = new String(Base64.getDecoder().decode(sesion.getValue()), StandardCharsets.UTF_8);
		return jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class, id);
	}

}
