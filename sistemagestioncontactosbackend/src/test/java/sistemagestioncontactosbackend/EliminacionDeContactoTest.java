package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Eliminación de un contacto con confirmación (T-30, RF-18). Cada prueba va en una transacción que se
 * deshace al terminar. Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EliminacionDeContactoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManager entidades;

	// Página de confirmación

	@Test
	void elDetalleOfreceElEnlaceEliminar() throws Exception {
		Long id = servicio.crear(contacto("00000301"));

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("href=\"/contactos/" + id + "/eliminar\"")));
	}

	@Test
	void eliminarAbreLaPaginaDeConfirmacionSinBorrarNada() throws Exception {
		Long id = servicio.crear(contacto("00000302"));

		mvc.perform(get("/contactos/{id}/eliminar", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/confirmar-eliminar"))
				.andExpect(content().string(allOf(
						containsString("Eliminar contacto"),
						// el formulario que confirma es un POST con token CSRF
						containsString("action=\"/contactos/" + id + "/eliminar\""),
						containsString("method=\"post\""),
						containsString("name=\"_csrf\""),
						// Cancelar vuelve al detalle
						containsString("href=\"/contactos/" + id + "\""))));

		entidades.flush();
		assertThat(contar("contacto", id)).isEqualTo(1);
		assertThat(contarHijos(id)).isEqualTo(4);
	}

	// Caso válido

	@Test
	void confirmarEliminaElContactoConSusTelefonosYCorreosYVuelveALaListaConAviso() throws Exception {
		Long id = servicio.crear(contacto("00000303"));
		entidades.flush();
		assertThat(contarHijos(id)).isEqualTo(4);

		mvc.perform(post("/contactos/{id}/eliminar", id).with(CON_SESION).with(csrf()))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/contactos"))
				.andExpect(flash().attribute("aviso", "Contacto eliminado"));

		entidades.flush();
		assertThat(contar("contacto", id)).isZero();
		assertThat(contarHijos(id)).isZero();
		mvc.perform(get("/contactos/{id}", id).with(CON_SESION)).andExpect(status().isNotFound());
	}

	@Test
	void despuesDeEliminarSuDniSePuedeRegistrarDeNuevo() throws Exception {
		Long id = servicio.crear(contacto("00000304"));

		mvc.perform(post("/contactos/{id}/eliminar", id).with(CON_SESION).with(csrf()))
				.andExpect(status().isFound());
		entidades.flush();

		Long nuevo = servicio.crear(contacto("00000304"));
		assertThat(nuevo).isNotEqualTo(id);
	}

	@Test
	void eliminarUnContactoNoAfectaALosDemas() throws Exception {
		Long eliminado = servicio.crear(contacto("00000305"));
		Long otro = servicio.crear(contacto("00000306"));

		mvc.perform(post("/contactos/{id}/eliminar", eliminado).with(CON_SESION).with(csrf()))
				.andExpect(status().isFound());

		entidades.flush();
		assertThat(contar("contacto", otro)).isEqualTo(1);
		assertThat(contarHijos(otro)).isEqualTo(4);
	}

	// Rechazos

	/** Abrir la ruta con GET nunca borra (RF-18). */
	@Test
	void conGetNoSeBorraNada() throws Exception {
		Long id = servicio.crear(contacto("00000307"));

		mvc.perform(get("/contactos/{id}/eliminar", id).with(CON_SESION)).andExpect(status().isOk());
		mvc.perform(get("/contactos/{id}/eliminar", id).with(CON_SESION).param("confirmar", "true"))
				.andExpect(status().isOk());

		entidades.flush();
		assertThat(contar("contacto", id)).isEqualTo(1);
	}

	@Test
	void sinTokenCsrfNoSeEliminaYDa403() throws Exception {
		Long id = servicio.crear(contacto("00000308"));

		mvc.perform(post("/contactos/{id}/eliminar", id).with(CON_SESION))
				.andExpect(status().isForbidden());

		entidades.flush();
		assertThat(contar("contacto", id)).isEqualTo(1);
	}

	@Test
	void sinSesionLaEliminacionRedirigeAlLoginYNoBorra() throws Exception {
		Long id = servicio.crear(contacto("00000309"));

		mvc.perform(get("/contactos/{id}/eliminar", id))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
		mvc.perform(post("/contactos/{id}/eliminar", id).with(csrf()))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));

		entidades.flush();
		assertThat(contar("contacto", id)).isEqualTo(1);
	}

	@Test
	void eliminarUnContactoQueNoExisteDa404() throws Exception {
		mvc.perform(get("/contactos/{id}/eliminar", 999999999L).with(CON_SESION))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Contacto no encontrado")));
		mvc.perform(post("/contactos/{id}/eliminar", 999999999L).with(CON_SESION).with(csrf()))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Contacto no encontrado")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "abc", "1x" })
	void unIdNoNumericoDa404(String id) throws Exception {
		mvc.perform(get("/contactos/{id}/eliminar", id).with(CON_SESION))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("Contacto no encontrado")));
		mvc.perform(post("/contactos/{id}/eliminar", id).with(CON_SESION).with(csrf()))
				.andExpect(status().isNotFound());
	}

	// Ayudas

	private ContactoForm contacto(String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321"), new TelefonoForm("014567890")));
		formulario.setCorreos(List.of(new CorreoForm("maria@ejemplo.pe"), new CorreoForm("ventas@ejemplo.pe")));
		return formulario;
	}

	private long contar(String tabla, Long id) {
		return jdbc.queryForObject("select count(*) from " + tabla + " where id = ?", Long.class, id);
	}

	/** Teléfonos y correos del contacto. */
	private long contarHijos(Long contactoId) {
		return jdbc.queryForObject("""
				select (select count(*) from telefono where contacto_id = ?)
				     + (select count(*) from correo_contacto where contacto_id = ?)
				""", Long.class, contactoId, contactoId);
	}

}
