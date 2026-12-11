package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;
import sistemagestioncontactosbackend.usuario.repository.UsuarioRepository;

/**
 * Inicio de sesión con correo y contraseña (T-08, RF-01).
 * Usa un esquema propio y vacío de la base de pruebas, para que el administrador
 * inicial se cree al arrancar. El esquema se borra al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
class InicioDeSesionTest {

	private static final String ESQUEMA = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	private static final String CORREO_ADMIN = "admin.prueba@ejemplo.pe";

	private static final String CONTRASENA = "ClaveFicticia2026";

	private static final String CORREO_INACTIVO = "inactivo@ejemplo.pe";

	/** Más de los 100 caracteres que admite el script original de Spring Session. */
	private static final String CORREO_LARGO = "a".repeat(60) + "@" + "b".repeat(60) + ".pe";

	private static final String MENSAJE = "Correo o contraseña incorrectos";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private PasswordEncoder cifrador;

	@Autowired
	private JdbcTemplate jdbc;

	@DynamicPropertySource
	static void esquemaPropio(DynamicPropertyRegistry propiedades) {
		propiedades.add("spring.datasource.hikari.schema", () -> ESQUEMA);
		propiedades.add("spring.datasource.hikari.connection-init-sql", () -> "create schema if not exists " + ESQUEMA);
		propiedades.add("app.admin.contrasena", () -> CONTRASENA);
	}

	@BeforeAll
	void crearLosDemasUsuarios() {
		String hash = cifrador.encode(CONTRASENA);
		usuarios.save(new Usuario("Persona Inactiva", CORREO_INACTIVO, hash, Rol.USUARIO));
		usuarios.save(new Usuario("Persona Con Correo Largo", CORREO_LARGO, hash, Rol.USUARIO));
		jdbc.update("update usuario set activo = false where correo = ?", CORREO_INACTIVO);
	}

	@AfterAll
	void borrarElEsquema() {
		jdbc.execute("drop schema if exists " + ESQUEMA + " cascade");
	}

	@Test
	void muestraElFormularioSinMensajeDeError() throws Exception {
		mvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("name=\"username\""),
						containsString("name=\"password\""),
						containsString("name=\"_csrf\""),
						not(containsString(MENSAJE)))));
	}

	@Test
	void elAdminInicialEntraConSuCorreoEnMayusculasYLlegaAContactos() throws Exception {
		Cookie sesion = iniciarSesion(CORREO_ADMIN.toUpperCase(Locale.ROOT));

		mvc.perform(get("/contactos").cookie(sesion))
				.andExpect(status().isOk());
		assertThat(jdbc.queryForList("select principal_name from spring_session", String.class))
				.contains(CORREO_ADMIN);
	}

	@Test
	void conSesionLaPaginaDeLoginLlevaAContactos() throws Exception {
		Cookie sesion = iniciarSesion(CORREO_ADMIN);

		mvc.perform(get("/login").cookie(sesion))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/contactos"));
	}

	@Test
	void entraTambienConUnCorreoDeMasDe100Caracteres() throws Exception {
		iniciarSesion(CORREO_LARGO);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({
			"correo que no existe, nadie@ejemplo.pe, ClaveFicticia2026",
			"contraseña incorrecta, admin.prueba@ejemplo.pe, OtraClave2026",
			"usuario inactivo, inactivo@ejemplo.pe, ClaveFicticia2026" })
	void elRechazoMuestraSiempreElMismoMensaje(String caso, String correo, String contrasena) throws Exception {
		MvcResult intento = mvc.perform(formLogin("/login").user(correo).password(contrasena))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login?error"))
				.andReturn();

		mvc.perform(get("/login?error"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(MENSAJE)));

		// El intento fallido no da acceso, aunque devuelva alguna cookie
		Cookie sesion = intento.getResponse().getCookie("SESSION");
		var peticion = get("/contactos");
		if (sesion != null) {
			peticion.cookie(sesion);
		}
		mvc.perform(peticion)
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	private Cookie iniciarSesion(String correo) throws Exception {
		Cookie sesion = mvc.perform(formLogin("/login").user(correo).password(CONTRASENA))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/contactos"))
				.andReturn()
				.getResponse()
				.getCookie("SESSION");
		assertThat(sesion).isNotNull();
		return sesion;
	}

}
