package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
 * Edición de un contacto (T-28, RF-17 y RF-11). Cada prueba va en una transacción que se deshace al
 * terminar. Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EdicionDeContactoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	private static final String CORREO = "edicion.prueba@ejemplo.pe";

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

	// Formulario de edición

	@Test
	void elDetalleOfreceElEnlaceEditar() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000281"));

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(containsString("Editar"),
						containsString("href=\"/contactos/" + id + "/editar\""))));
	}

	@Test
	void elFormularioDeEdicionMuestraLosDatosActualesYEnviaAlContacto() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000282"));

		mvc.perform(get("/contactos/{id}/editar", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(content().string(allOf(
						containsString("Editar contacto"),
						containsString("action=\"/contactos/" + id + "\""),
						containsString("name=\"_csrf\""),
						containsString("value=\"00000282\""),
						containsString("value=\"987654321\""), containsString("value=\"014567890\""),
						containsString("value=\"maria@ejemplo.pe\""),
						containsString("value=\"ventas@ejemplo.pe\""),
						// quedan filas vacías hasta completar cinco
						containsString("name=\"telefonos[4].numero\""),
						containsString("name=\"correos[4].correo\""))));
	}

	// Caso válido

	@Test
	void cambiaUnTelefonoAnadeUnCorreoYQuitaOtroYElDetalleMuestraElAvisoConLosCambios() throws Exception {
		usuarios.save(new Usuario("Persona de Prueba", CORREO, cifrador.encode(CONTRASENA), Rol.USUARIO));
		Cookie sesion = mvc.perform(formLogin("/login").user(CORREO).password(CONTRASENA))
				.andReturn().getResponse().getCookie("SESSION");
		assertThat(sesion).isNotNull();
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000283"));

		mvc.perform(envio(id, "00000283", false).cookie(sesion)
						.param("telefonos[0].numero", "987654321")    // se mantiene
						.param("telefonos[1].numero", "+51 912 345 678") // sustituye a 014567890
						.param("correos[0].correo", "maria@ejemplo.pe")  // se mantiene
						.param("correos[1].correo", "")                  // se quita ventas@
						.param("correos[2].correo", "Nuevo@Ejemplo.PE")) // se añade
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/contactos/" + id))
				.andExpect(flash().attribute("aviso", "Contacto actualizado"));

		entidades.flush();
		assertThat(jdbc.queryForList("select numero from telefono where contacto_id = ? order by id", String.class,
				id)).containsExactly("987654321", "912345678");
		assertThat(jdbc.queryForList("select correo from correo_contacto where contacto_id = ? order by id",
				String.class, id)).containsExactly("maria@ejemplo.pe", "nuevo@ejemplo.pe");

		String detalle = mvc.perform(get("/contactos/{id}", id).cookie(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(detalle).contains("Contacto actualizado", "912 345 678", "nuevo@ejemplo.pe")
				.doesNotContain("ventas@ejemplo.pe", "456 7890");
		// el aviso se muestra una sola vez
		mvc.perform(get("/contactos/{id}", id).cookie(sesion))
				.andExpect(content().string(not(containsString("Contacto actualizado"))));
	}

	@Test
	void cambiarLosNombresActualizaLaBusqueda() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000284"));

		mvc.perform(post("/contactos/{id}", id).with(csrf()).with(CON_SESION)
						.param("primerNombre", "María")
						.param("apellidoPaterno", "Pérez")
						.param("dni", "00000284")
						.param("tipo", "CLIENTE")
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isFound());

		mvc.perform(get("/contactos").param("q", "perez").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/contactos/" + id)));
	}

	@Test
	void guardarConSuPropioDniNoEsUnDuplicado() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000285"));

		mvc.perform(envio(id, "00000285", true)
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/contactos/" + id));
	}

	// Rechazos

	@Test
	void quitarTodosLosTelefonosSeRechazaYConservaLoEscrito() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000286"));

		mvc.perform(envio(id, "00000286", true)
						.param("segundoNombre", "Elena")
						.param("telefonos[0].numero", "")
						.param("telefonos[1].numero", "")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(model().attributeHasFieldErrors("contacto", "telefonos"))
				.andExpect(content().string(allOf(
						containsString("Ingresa al menos un teléfono"),
						// sigue siendo el formulario de edición y conserva lo escrito
						containsString("action=\"/contactos/" + id + "\""),
						containsString("value=\"Elena\""),
						containsString("value=\"maria@ejemplo.pe\""))));

		entidades.flush();
		assertThat(jdbc.queryForList("select numero from telefono where contacto_id = ? order by id", String.class,
				id)).containsExactly("987654321", "014567890");
	}

	@Test
	void ponerElDniDeOtroContactoSeRechaza() throws Exception {
		servicio.crear(contactoConDosTelefonosYDosCorreos("00000287"));
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000288"));

		mvc.perform(envio(id, "00000287", true)
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "dni"))
				.andExpect(content().string(allOf(
						containsString("Ya existe un contacto con ese DNI"), containsString("value=\"00000287\""))));

		entidades.flush();
		assertThat(jdbc.queryForObject("select dni from contacto where id = ?", String.class, id))
				.isEqualTo("00000288");
	}

	@Test
	void unDniDeSieteDigitosSeRechazaJuntoAlCampo() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000289"));

		mvc.perform(envio(id, "1234567", true)
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "dni"))
				.andExpect(content().string(containsString("El DNI debe tener 8 dígitos")));
	}

	// Tipo de contacto (T-05, RF-19)

	@Test
	void elFormularioDeEdicionTieneMarcadoElTipoActual() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000292", "PROVEEDOR"));

		String pagina = mvc.perform(get("/contactos/{id}/editar", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(radioDelTipo(pagina, "PROVEEDOR")).contains("checked");
		assertThat(radioDelTipo(pagina, "CLIENTE")).doesNotContain("checked");
		assertThat(radioDelTipo(pagina, "AMBOS")).doesNotContain("checked");
	}

	@Test
	void cambiarDeClienteAAmbosSeGuardaYElDetalleMuestraAmbos() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000293"));

		mvc.perform(envio(id, "00000293", true, "AMBOS")
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/contactos/" + id))
				.andExpect(flash().attribute("aviso", "Contacto actualizado"));

		assertThat(tipoGuardado(id)).isEqualTo("AMBOS");
		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(">Ambos<")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "VIP", "", "ambos" })
	void editarConUnTipoInvalidoSeRechazaYElTipoGuardadoNoCambia(String tipo) throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000294"));

		mvc.perform(envio(id, "00000294", true, tipo)
						.param("segundoNombre", "Elena")
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(model().attributeHasFieldErrors("contacto", "tipo"))
				.andExpect(content().string(allOf(
						containsString("Elige el tipo de contacto"),
						containsString("action=\"/contactos/" + id + "\""),
						containsString("value=\"Elena\""))));

		assertThat(tipoGuardado(id)).isEqualTo("CLIENTE");
	}

	@Test
	void editarSinEnviarElTipoSeRechazaYElTipoGuardadoNoCambia() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000295", "PROVEEDOR"));

		mvc.perform(envio(id, "00000295", true, null)
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "tipo"))
				.andExpect(content().string(containsString("Elige el tipo de contacto")));

		assertThat(tipoGuardado(id)).isEqualTo("PROVEEDOR");
	}

	// Contacto inexistente o id no válido

	@Test
	void editarUnContactoQueNoExisteDa404() throws Exception {
		mvc.perform(get("/contactos/{id}/editar", 999999999L).with(CON_SESION))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Contacto no encontrado")));
		mvc.perform(envio(999999999L, "00000290", true)
						.param("telefonos[0].numero", "987654321")
						.param("correos[0].correo", "maria@ejemplo.pe"))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Contacto no encontrado")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "abc", "1x" })
	void unIdNoNumericoDa404(String id) throws Exception {
		mvc.perform(get("/contactos/{id}/editar", id).with(CON_SESION))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Contacto no encontrado")));
	}

	// Acceso (RF-05)

	@Test
	void sinSesionLaEdicionRedirigeAlLogin() throws Exception {
		mvc.perform(get("/contactos/1/editar"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
		mvc.perform(post("/contactos/1").with(csrf()))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void sinTokenCsrfElEnvioDeLaEdicionRecibe403() throws Exception {
		Long id = servicio.crear(contactoConDosTelefonosYDosCorreos("00000291"));

		mvc.perform(post("/contactos/{id}", id).with(CON_SESION).param("primerNombre", "Otra"))
				.andExpect(status().isForbidden());
	}

	// Ayudas

	/** Un envío de edición con los nombres de siempre (María Quispe), el DNI dado y el tipo Cliente. Cada prueba añade el resto. */
	private MockHttpServletRequestBuilder envio(Long id, String dni, boolean sesionSimulada) {
		return envio(id, dni, sesionSimulada, "CLIENTE");
	}

	/** Igual que el anterior con el tipo dado; con null no se envía el campo tipo. */
	private MockHttpServletRequestBuilder envio(Long id, String dni, boolean sesionSimulada, String tipo) {
		MockHttpServletRequestBuilder peticion = post("/contactos/{id}", id).with(csrf());
		if (sesionSimulada) {
			peticion.with(CON_SESION);
		}
		peticion.param("primerNombre", "María")
				.param("apellidoPaterno", "Quispe")
				.param("dni", dni);
		if (tipo != null) {
			peticion.param("tipo", tipo);
		}
		return peticion;
	}

	/** La etiqueta input del radio con ese valor, tal como sale en la página. */
	private static String radioDelTipo(String pagina, String valor) {
		Matcher radio = Pattern.compile("<input[^>]*type=\"radio\"[^>]*value=\"" + valor + "\"[^>]*>").matcher(pagina);
		assertThat(radio.find()).as("radio %s en la página", valor).isTrue();
		return radio.group();
	}

	private String tipoGuardado(Long id) {
		entidades.flush();
		return jdbc.queryForObject("select tipo_contacto from contacto where id = ?", String.class, id);
	}

	private ContactoForm contactoConDosTelefonosYDosCorreos(String dni) {
		return contactoConDosTelefonosYDosCorreos(dni, "CLIENTE");
	}

	private ContactoForm contactoConDosTelefonosYDosCorreos(String dni, String tipo) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo(tipo);
		formulario.setTelefonos(List.of(new TelefonoForm("987654321"), new TelefonoForm("014567890")));
		formulario.setCorreos(List.of(new CorreoForm("maria@ejemplo.pe"), new CorreoForm("ventas@ejemplo.pe")));
		return formulario;
	}

}
