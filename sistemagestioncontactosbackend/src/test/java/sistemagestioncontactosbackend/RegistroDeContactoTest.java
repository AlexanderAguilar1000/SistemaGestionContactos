package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.service.ContactoService;
import sistemagestioncontactosbackend.usuario.model.Rol;
import sistemagestioncontactosbackend.usuario.model.Usuario;
import sistemagestioncontactosbackend.usuario.repository.UsuarioRepository;

/**
 * Registro de un contacto desde el formulario (T-24, RF-09 a RF-13). Cada prueba va en una transacción
 * que se deshace al terminar. Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistroDeContactoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	private static final String CORREO = "registro.prueba@ejemplo.pe";

	private static final String CONTRASENA = "ClaveFicticia2026";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManager entidades;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private PasswordEncoder cifrador;

	// Formulario vacío

	@Test
	void laListaOfreceElEnlaceANuevoContacto() throws Exception {
		mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(containsString("Nuevo contacto"),
						containsString("href=\"/contactos/nuevo\""))));
	}

	@Test
	void elFormularioNuevoTieneTodosLosCamposYFilasParaCincoTelefonosYCincoCorreos() throws Exception {
		mvc.perform(get("/contactos/nuevo").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(content().string(allOf(
						containsString("name=\"primerNombre\""), containsString("name=\"segundoNombre\""),
						containsString("name=\"apellidoPaterno\""), containsString("name=\"apellidoMaterno\""),
						containsString("name=\"dni\""),
						containsString("name=\"telefonos[0].numero\""), containsString("name=\"telefonos[4].numero\""),
						containsString("name=\"correos[0].correo\""), containsString("name=\"correos[4].correo\""),
						// th:action añade el token CSRF
						containsString("name=\"_csrf\""))));
	}

	// Caso válido

	@Test
	void registraUnContactoConDosTelefonosYDosCorreosYLlevaASuDetalle() throws Exception {
		long antes = contarContactos();

		mvc.perform(envio("00000241")
						.param("telefonos[0].numero", "+51 987 654 321")
						.param("telefonos[1].numero", "(01) 456-7890")
						.param("telefonos[2].numero", "")
						.param("correos[0].correo", "Maria@Ejemplo.PE")
						.param("correos[1].correo", "ventas@ejemplo.pe")
						.param("correos[2].correo", ""))
				.andExpect(status().isFound())
				.andExpect(redirectedUrlPattern("/contactos/*"))
				.andExpect(flash().attribute("aviso", "Contacto registrado"));

		entidades.flush();
		assertThat(contarContactos()).isEqualTo(antes + 1);
		assertThat(jdbc.queryForList("""
				select t.numero from telefono t join contacto c on c.id = t.contacto_id
				where c.dni = '00000241' order by t.id
				""", String.class)).containsExactly("987654321", "014567890");
		assertThat(jdbc.queryForList("""
				select r.correo from correo_contacto r join contacto c on c.id = r.contacto_id
				where c.dni = '00000241' order by r.id
				""", String.class)).containsExactly("maria@ejemplo.pe", "ventas@ejemplo.pe");
	}

	/**
	 * El recorrido completo con una sesión real (la de Spring Session): el aviso viaja en la sesión
	 * desde el envío hasta el detalle, y solo se muestra una vez.
	 */
	@Test
	void despuesDeRegistrarElDetalleMuestraElAvisoUnaSolaVez() throws Exception {
		usuarios.save(new Usuario("Persona de Prueba", CORREO, cifrador.encode(CONTRASENA), Rol.USUARIO));
		Cookie sesion = mvc.perform(formLogin("/login").user(CORREO).password(CONTRASENA))
				.andReturn().getResponse().getCookie("SESSION");
		assertThat(sesion).isNotNull();

		String detalle = mvc.perform(envio("00000242", false)
						.cookie(sesion)
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isFound())
				.andReturn().getResponse().getRedirectedUrl();

		mvc.perform(get(detalle).cookie(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Contacto registrado")));
		mvc.perform(get(detalle).cookie(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("Contacto registrado"))));
	}

	@Test
	void sinElAvisoElDetalleNoLoMuestra() throws Exception {
		Long id = servicio.crear(contactoValido("00000243"));

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("Contacto registrado"))));
	}

	// Rechazos: el error va junto al campo y se conserva lo escrito

	@Test
	void unDniDeSieteDigitosSeRechazaJuntoAlCampoYConservaLoEscrito() throws Exception {
		long antes = contarContactos();

		mvc.perform(envio("1234567")
						.param("segundoNombre", "Elena")
						.param("telefonos[0].numero", "987654321")
						.param("telefonos[1].numero", "014567890")
						.param("correos[0].correo", "maria@ejemplo.pe")
						.param("correos[1].correo", "ventas@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(model().attributeHasFieldErrorCode("contacto", "dni", "regla"))
				.andExpect(model().attributeHasFieldErrors("contacto", "dni"))
				.andExpect(model().errorCount(1))
				// Lo escrito se conserva. En el HTML, Thymeleaf escribe "María" como "Mar&iacute;a", que el
				// navegador muestra bien; por eso los textos con tilde se comprueban en el modelo
				.andExpect(model().attribute("contacto", hasProperty("primerNombre", is("María"))))
				.andExpect(content().string(allOf(
						containsString("El DNI debe tener 8 dígitos"),
						containsString("value=\"Elena\""),
						containsString("value=\"Quispe\""), containsString("value=\"1234567\""),
						containsString("value=\"987654321\""), containsString("value=\"014567890\""),
						containsString("value=\"maria@ejemplo.pe\""),
						containsString("value=\"ventas@ejemplo.pe\""))));

		entidades.flush();
		assertThat(contarContactos()).isEqualTo(antes);
	}

	@Test
	void unDniYaUsadoSeRechazaConSuMensaje() throws Exception {
		servicio.crear(contactoValido("00000244"));

		mvc.perform(envio("00000244")
						.param("telefonos[0].numero", "912345678")
						.param("correos[0].correo", "otra@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "dni"))
				.andExpect(content().string(allOf(
						containsString("Ya existe un contacto con ese DNI"),
						containsString("value=\"00000244\""),
						containsString("value=\"912345678\""))));
	}

	@Test
	void unFormularioVacioMuestraTodosLosErroresALaVez() throws Exception {
		mvc.perform(post("/contactos").with(CON_SESION).with(csrf()))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(model().attributeHasFieldErrors("contacto", "primerNombre", "apellidoPaterno", "dni",
						"telefonos", "correos"))
				.andExpect(content().string(allOf(
						containsString("Este campo es obligatorio"),
						containsString("Ingresa al menos un teléfono"),
						containsString("Ingresa al menos un correo"))));
	}

	@Test
	void unTelefonoNoValidoSeMarcaEnSuFila() throws Exception {
		mvc.perform(envio("00000245")
						.param("telefonos[0].numero", "987654321")
						.param("telefonos[1].numero", "812345678")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "telefonos[1].numero"))
				.andExpect(model().errorCount(1))
				.andExpect(content().string(allOf(
						containsString("Teléfono no válido"), containsString("value=\"812345678\""))));
	}

	@Test
	void unCorreoRepetidoSeMarcaEnSuFila() throws Exception {
		mvc.perform(envio("00000246")
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe")
						.param("correos[1].correo", "MARIA@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "correos[1].correo"))
				.andExpect(content().string(containsString("Este correo está repetido")));
	}

	@Test
	void unSextoTelefonoSeRechazaConSuMensaje() throws Exception {
		MockHttpServletRequestBuilder peticion = envio("00000247")
				.param("correos[0].correo", "maria@ejemplo.pe");
		for (int fila = 0; fila < 6; fila++) {
			peticion.param("telefonos[" + fila + "].numero", "90000000" + fila);
		}

		mvc.perform(peticion)
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "telefonos"))
				.andExpect(content().string(containsString("Máximo 5 teléfonos")));
	}

	/** El formulario siempre exige el token CSRF (RF-05). */
	@Test
	void sinTokenCsrfElFormularioRecibe403() throws Exception {
		mvc.perform(post("/contactos").with(CON_SESION).param("primerNombre", "María"))
				.andExpect(status().isForbidden());
	}

	// Ayudas

	/** Un envío con los nombres de siempre y el DNI dado. Cada prueba añade teléfonos y correos. */
	private MockHttpServletRequestBuilder envio(String dni) {
		return envio(dni, true);
	}

	/** Con sesionSimulada = false, la sesión es la que lleve la petición (una cookie real). */
	private MockHttpServletRequestBuilder envio(String dni, boolean sesionSimulada) {
		MockHttpServletRequestBuilder peticion = post("/contactos").with(csrf());
		if (sesionSimulada) {
			peticion.with(CON_SESION);
		}
		return peticion
				.param("primerNombre", "María")
				.param("apellidoPaterno", "Quispe")
				.param("dni", dni);
	}

	private ContactoForm contactoValido(String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("maria@ejemplo.pe")));
		return formulario;
	}

	private long contarContactos() {
		return jdbc.queryForObject("select count(*) from contacto", Long.class);
	}

}
