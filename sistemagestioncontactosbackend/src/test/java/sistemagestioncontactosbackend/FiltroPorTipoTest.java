package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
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
import sistemagestioncontactosbackend.contacto.model.TipoContacto;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Filtro de la lista por Cliente o Proveedor (T-08, RF-20). Cada prueba va en una transacción que se
 * deshace al terminar y empieza con la tabla de contactos vacía. Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FiltroPorTipoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private JdbcTemplate jdbc;

	private int siguienteDni = 71000000;

	@BeforeEach
	void tablaVacia() {
		jdbc.update("DELETE FROM contacto");
	}

	// Cantidades: 3 Cliente, 2 Ambos y 4 Proveedor

	@Test
	void elFiltroClienteMuestraClienteYAmbosYNingunProveedor() {
		crearLosNueve();

		var pagina = servicio.buscar(null, "0", "CLIENTE");

		assertThat(pagina.total()).isEqualTo(5);
		assertThat(pagina.contactos()).extracting(c -> c.tipo())
				.containsOnly(TipoContacto.CLIENTE, TipoContacto.AMBOS)
				.doesNotContain(TipoContacto.PROVEEDOR);
	}

	@Test
	void elFiltroProveedorMuestraProveedorYAmbosYNingunCliente() {
		crearLosNueve();

		var pagina = servicio.buscar(null, "0", "PROVEEDOR");

		assertThat(pagina.total()).isEqualTo(6);
		assertThat(pagina.contactos()).extracting(c -> c.tipo())
				.containsOnly(TipoContacto.PROVEEDOR, TipoContacto.AMBOS)
				.doesNotContain(TipoContacto.CLIENTE);
	}

	@Test
	void elFiltroTodosYLaListaSinFiltroMuestranLosNueve() {
		crearLosNueve();

		assertThat(servicio.buscar(null, "0", "TODOS").total()).isEqualTo(9);
		assertThat(servicio.buscar(null, "0", null).total()).isEqualTo(9);
		assertThat(servicio.listar("0").total()).isEqualTo(9);
	}

	@Test
	void laPaginaIndicaElFiltroAplicado() {
		assertThat(servicio.buscar(null, "0", "CLIENTE").filtro().name()).isEqualTo("CLIENTE");
		assertThat(servicio.buscar(null, "0", "PROVEEDOR").filtro().name()).isEqualTo("PROVEEDOR");
		assertThat(servicio.buscar(null, "0", null).filtro().name()).isEqualTo("TODOS");
	}

	@Test
	void elFiltroNoCambiaElOrdenDeLaLista() {
		crear("Zoe", "Zamora", "CLIENTE");
		crear("Ana", "Aguilar", "AMBOS");
		crear("Beto", "Benites", "PROVEEDOR");
		crear("Carla", "Castro", "CLIENTE");

		assertThat(servicio.buscar(null, "0", "CLIENTE").contactos()).extracting(c -> c.nombreCompleto())
				.containsExactly("Ana Aguilar", "Carla Castro", "Zoe Zamora");
	}

	// Cambio de tipo

	@Test
	void unContactoEditadoDeClienteAAmbosPasaAAparecerTambienEnElFiltroProveedor() {
		Long id = crear("Ana", "Aguilar", "CLIENTE");
		assertThat(servicio.buscar(null, "0", "PROVEEDOR").total()).isZero();

		ContactoForm formulario = servicio.paraEditar(id);
		formulario.setTipo("AMBOS");
		servicio.actualizar(id, formulario);

		assertThat(servicio.buscar(null, "0", "PROVEEDOR").contactos()).extracting(c -> c.id())
				.containsExactly(id);
		assertThat(servicio.buscar(null, "0", "CLIENTE").contactos()).extracting(c -> c.id())
				.containsExactly(id);
	}

	// Pantalla

	@Test
	void laPantallaFiltraPorClienteYPorProveedor() throws Exception {
		crear("Ana", "Aguilar", "CLIENTE");
		crear("Beto", "Benites", "PROVEEDOR");
		crear("Carla", "Castro", "AMBOS");

		mvc.perform(get("/contactos").param("tipo", "CLIENTE").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Aguilar")))
				.andExpect(content().string(containsString("Carla Castro")))
				.andExpect(content().string(not(containsString("Beto Benites"))));

		mvc.perform(get("/contactos").param("tipo", "PROVEEDOR").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Beto Benites")))
				.andExpect(content().string(containsString("Carla Castro")))
				.andExpect(content().string(not(containsString("Ana Aguilar"))));

		mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Aguilar")))
				.andExpect(content().string(containsString("Beto Benites")))
				.andExpect(content().string(containsString("Carla Castro")));
	}

	@Test
	void filtrarPorClienteCuandoSoloHayProveedorMuestraQueNoSeEncontroNada() throws Exception {
		crear("Beto", "Benites", "PROVEEDOR");
		crear("Dora", "Díaz", "PROVEEDOR");

		mvc.perform(get("/contactos").param("tipo", "CLIENTE").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No se encontraron contactos")))
				.andExpect(content().string(not(containsString("Beto Benites"))));
	}

	@Test
	void elSelectorDelBuscadorOfreceTodosClienteYProveedorYMarcaElFiltroAplicado() throws Exception {
		String sinFiltro = mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(sinFiltro).contains("<select", "name=\"tipo\"", ">Todos<", ">Cliente<", ">Proveedor<");
		assertThat(opcion(sinFiltro, "TODOS")).contains("selected");
		assertThat(opcion(sinFiltro, "CLIENTE")).doesNotContain("selected");

		String conCliente = mvc.perform(get("/contactos").param("tipo", "CLIENTE").with(CON_SESION))
				.andReturn().getResponse().getContentAsString();
		assertThat(opcion(conCliente, "CLIENTE")).contains("selected");
		assertThat(opcion(conCliente, "TODOS")).doesNotContain("selected");

		String conProveedor = mvc.perform(get("/contactos").param("tipo", "PROVEEDOR").with(CON_SESION))
				.andReturn().getResponse().getContentAsString();
		assertThat(opcion(conProveedor, "PROVEEDOR")).contains("selected");
	}

	// Filtro no válido (T-09, RF-20)

	@ParameterizedTest(name = "tipo={0}")
	@ValueSource(strings = { "abc", "AMBOS", "ambos", "VIP", "", " ", "TODOS", "CLIENTE,PROVEEDOR", "%25", "'", "99999999999999999999" })
	void unFiltroQueNoEsUnaOpcionMuestraLosNueveContactosSinError(String tipo) throws Exception {
		crearLosNueve();

		String pagina = mvc.perform(get("/contactos").param("tipo", tipo).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/lista"))
				.andExpect(content().string(not(containsString("No se encontraron contactos"))))
				.andReturn().getResponse().getContentAsString();

		// los nueve contactos (3 Cliente, 2 Ambos y 4 Proveedor) y el selector en Todos
		assertThat(pagina).contains("CliA Torres", "CliC Torres", "AmbA Torres", "AmbB Torres", "ProA Torres",
				"ProD Torres");
		assertThat(opcion(pagina, "TODOS")).contains("selected");
		assertThat(opcion(pagina, "CLIENTE")).doesNotContain("selected");
		assertThat(opcion(pagina, "PROVEEDOR")).doesNotContain("selected");
	}

	@Test
	void conUnFiltroNoValidoElServicioDevuelveLosNueveYElFiltroTodos() {
		crearLosNueve();

		for (String tipo : new String[] { "abc", "AMBOS", "" }) {
			var pagina = servicio.buscar(null, "0", tipo);

			assertThat(pagina.total()).as("tipo=%s", tipo).isEqualTo(9);
			assertThat(pagina.filtro().name()).isEqualTo("TODOS");
		}
	}

	@Test
	void unFiltroNoValidoNoEsUnErrorAunqueNoHayaContactos() throws Exception {
		mvc.perform(get("/contactos").param("tipo", "abc").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No se encontraron contactos")));
	}

	// Ayudas

	/** La etiqueta option con ese valor, tal como sale en la página. */
	private static String opcion(String pagina, String valor) {
		Matcher opcion = Pattern.compile("<option[^>]*value=\"" + valor + "\"[^>]*>").matcher(pagina);
		assertThat(opcion.find()).as("opción %s en la página", valor).isTrue();
		return opcion.group();
	}

	/** 3 Cliente, 2 Ambos y 4 Proveedor. */
	private void crearLosNueve() {
		for (int i = 0; i < 3; i++) {
			crear("Cli" + (char) ('A' + i), "Torres", "CLIENTE");
		}
		for (int i = 0; i < 2; i++) {
			crear("Amb" + (char) ('A' + i), "Torres", "AMBOS");
		}
		for (int i = 0; i < 4; i++) {
			crear("Pro" + (char) ('A' + i), "Torres", "PROVEEDOR");
		}
	}

	private Long crear(String primerNombre, String apellidoPaterno, String tipo) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre(primerNombre);
		formulario.setApellidoPaterno(apellidoPaterno);
		formulario.setDni(String.valueOf(siguienteDni++));
		formulario.setTipo(tipo);
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("persona@ejemplo.pe")));
		return servicio.crear(formulario);
	}

}
