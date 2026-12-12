package sistemagestioncontactosbackend;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import jakarta.servlet.RequestDispatcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Detalle de un contacto (T-23, RF-16). Cada prueba va en una transacción que se deshace al terminar.
 * Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DetalleDeContactoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void muestraLosNombresElDniLosTelefonosConFormatoLosCorreosYElAvatar() throws Exception {
		ContactoForm formulario = formularioMinimo("00000231");
		formulario.setSegundoNombre("Elena");
		formulario.setApellidoMaterno("Ñahui");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321"), new TelefonoForm("014567890"),
				new TelefonoForm("044123456")));
		formulario.setCorreos(
				List.of(new CorreoForm("maria@ejemplo.pe"), new CorreoForm("ventas@ejemplo.pe")));
		Long id = servicio.crear(formulario);

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/detalle"))
				.andExpect(content().string(allOf(
						containsString("María Elena Quispe Ñahui"),
						containsString("María"), containsString("Elena"),
						containsString("Quispe"), containsString("Ñahui"),
						containsString("00000231"),
						containsString("987 654 321"), containsString("(01) 456-7890"),
						containsString("(044) 123-456"),
						containsString("maria@ejemplo.pe"), containsString("ventas@ejemplo.pe"),
						containsString("src=\"/img/avatar.svg\""))));
	}

	// Tipo de contacto (spec 002, T-04, RF-19)

	@ParameterizedTest
	@CsvSource({ "CLIENTE, Cliente", "PROVEEDOR, Proveedor", "AMBOS, Ambos" })
	void elDetalleMuestraLaEtiquetaDelTipo(String tipo, String etiqueta) throws Exception {
		ContactoForm formulario = formularioMinimo("00000233");
		formulario.setTipo(tipo);
		Long id = servicio.crear(formulario);

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("<dt>Tipo</dt>"), containsString("<dd>" + etiqueta + "</dd>"))));
	}

	/**
	 * Un contacto registrado antes de la spec 002 quedó como CLIENTE al migrar (la migración se prueba en
	 * EsquemaContactosTest). Se inserta por SQL, sin pasar por el formulario, como estaba en esa base.
	 */
	@Test
	void unContactoAnteriorALaSpec002MuestraCliente() throws Exception {
		Long id = jdbc.queryForObject("""
				insert into contacto (primer_nombre, apellido_paterno, dni, tipo_contacto, texto_busqueda, creado_en, actualizado_en)
				values ('Luis', 'Rojas', '00000234', 'CLIENTE', 'luis rojas', now(), now())
				returning id
				""", Long.class);

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("<dt>Tipo</dt>"), containsString("<dd>Cliente</dd>"))));
	}

	@Test
	void muestraUnContactoSinDatosOpcionales() throws Exception {
		Long id = servicio.crear(formularioMinimo("00000232"));

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(containsString("00000232"), not(containsString("null")))));
	}

	@Test
	void elAvatarGenericoCargaConSesion() throws Exception {
		mvc.perform(get("/img/avatar.svg").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.valueOf("image/svg+xml")));
	}

	/** Un id que no existe, que no es un número o que no cabe en un número. */
	@ParameterizedTest(name = "/contactos/{0}")
	@ValueSource(strings = { "9223372036854775807", "0", "-1", "abc", "99999999999999999999" })
	void unContactoQueNoExisteDa404SinDetallesTecnicos(String id) throws Exception {
		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isNotFound())
				.andExpect(view().name("error/404"))
				.andExpect(content().string(allOf(
						containsString("Contacto no encontrado"),
						not(containsString("Exception")),
						not(containsString("org.springframework")),
						not(containsString("java.lang")))));
	}

	/** La misma plantilla 404 sirve para cualquier dirección que no exista, y ahí no habla de contactos. */
	@Test
	void unaDireccionQueNoExisteNoHablaDeContactos() throws Exception {
		mvc.perform(get("/error").with(CON_SESION)
						.accept(MediaType.TEXT_HTML)
						.requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404))
				.andExpect(status().isNotFound())
				.andExpect(content().string(allOf(
						containsString("Página no encontrada"),
						not(containsString("Contacto no encontrado")))));
	}

	private ContactoForm formularioMinimo(String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("maria@ejemplo.pe")));
		return formulario;
	}

}
