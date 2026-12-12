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
import java.util.stream.IntStream;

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
import sistemagestioncontactosbackend.contacto.dto.PaginaDeContactos;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Lista de contactos de 10 en 10 y su orden (T-26, RF-15). Cada prueba va en una transacción que se
 * deshace al terminar, y empieza con la tabla de contactos vacía. Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ListaDeContactosTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private JdbcTemplate jdbc;

	private int siguienteDni = 70000000;

	@BeforeEach
	void tablaVacia() {
		jdbc.update("DELETE FROM contacto");
	}

	// Páginas de 10

	@Test
	void con25ContactosHay3PaginasDe10Y10Y5() {
		crearVarios(25);

		PaginaDeContactos primera = servicio.listar("0");
		PaginaDeContactos segunda = servicio.listar("1");
		PaginaDeContactos tercera = servicio.listar("2");

		assertThat(primera.totalPaginas()).isEqualTo(3);
		assertThat(primera.total()).isEqualTo(25);
		assertThat(primera.contactos()).hasSize(10);
		assertThat(segunda.contactos()).hasSize(10);
		assertThat(tercera.contactos()).hasSize(5);
		assertThat(List.of(primera.numero(), segunda.numero(), tercera.numero())).containsExactly(0, 1, 2);
	}

	@Test
	void conExactamente10ContactosHayUnaSolaPagina() {
		crearVarios(10);

		PaginaDeContactos pagina = servicio.listar("0");

		assertThat(pagina.totalPaginas()).isEqualTo(1);
		assertThat(pagina.contactos()).hasSize(10);
	}

	@Test
	void sinContactosLaPrimeraPaginaEstaVacia() {
		PaginaDeContactos pagina = servicio.listar(null);

		assertThat(pagina.contactos()).isEmpty();
		assertThat(pagina.numero()).isZero();
		assertThat(pagina.totalPaginas()).isZero();
	}

	// Orden

	@Test
	void ordenaPorApellidoPaternoApellidoMaternoYPrimerNombre() {
		crear("Luis", "Zamora", "Pérez");
		crear("Ana", "Zamora", "Pérez");
		crear("Rosa", "Zamora", "Álvarez");
		crear("Carlos", "Benítez", "Zamora");

		assertThat(nombresDeLaLista()).containsExactly(
				"Carlos Benítez Zamora",
				"Rosa Zamora Álvarez",
				"Ana Zamora Pérez",
				"Luis Zamora Pérez");
	}

	@Test
	void laÑVaDespuesDeLaNYAntesDeLaO() {
		crear("Olga", "Ortiz", null);
		crear("Elena", "Ñahui", null);
		crear("Pedro", "Nuñez", null);
		crear("Nora", "Nolasco", null);

		assertThat(nombresDeLaLista()).containsExactly(
				"Nora Nolasco",
				"Pedro Nuñez",
				"Elena Ñahui",
				"Olga Ortiz");
	}

	@Test
	void sinApellidoMaternoVaAntesQueConApellidoMaterno() {
		crear("Ana", "Quispe", "Zamora");
		crear("Ana", "Quispe", null);

		assertThat(nombresDeLaLista()).containsExactly("Ana Quispe", "Ana Quispe Zamora");
	}

	@Test
	void conNombresIgualesDesempataLaFechaDeAltaYLuegoElId() {
		Long primero = crear("Ana", "Quispe", "Zamora");
		Long segundo = crear("Ana", "Quispe", "Zamora");
		Long tercero = crear("Ana", "Quispe", "Zamora");

		assertThat(servicio.listar("0").contactos()).extracting(c -> c.id())
				.containsExactly(primero, segundo, tercero);
	}

	// Página no válida o fuera de rango

	@Test
	void unaPaginaFueraDeRangoMuestraLaUltima() {
		crearVarios(25);

		PaginaDeContactos pagina = servicio.listar("99");

		assertThat(pagina.numero()).isEqualTo(2);
		assertThat(pagina.contactos()).hasSize(5);
	}

	@ParameterizedTest(name = "pagina={0}")
	@ValueSource(strings = { "abc", "-1", "", " ", "1.5", "99999999999999999999" })
	void unaPaginaQueNoEsUnNumeroValidoMuestraLaPrimera(String pagina) {
		crearVarios(25);

		PaginaDeContactos resultado = servicio.listar(pagina);

		assertThat(resultado.numero()).isZero();
		assertThat(resultado.contactos()).hasSize(10);
	}

	// Pantalla

	@Test
	void laPantallaMuestraLosContactosDeLaPaginaConSuEnlaceAlDetalleYLaPaginacion() throws Exception {
		Long id = crear("María", "Quispe", "Ñahui");
		crearVarios(11);

		mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/lista"))
				.andExpect(content().string(containsString("María Quispe Ñahui")))
				.andExpect(content().string(containsString("/contactos/" + id)))
				.andExpect(content().string(containsString("pagina=1")))
				.andExpect(content().string(not(containsString("No se encontraron contactos"))));
	}

	@Test
	void laPantallaConPagina99MuestraLaUltimaYConAbcLaPrimera() throws Exception {
		crearVarios(25);

		// Pagina 3 (índice 2): solo 5 filas, las últimas por nombre ("AnaU" a "AnaY")
		mvc.perform(get("/contactos").param("pagina", "99").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("AnaY Torres")))
				.andExpect(content().string(not(containsString("AnaA Torres"))));

		mvc.perform(get("/contactos").param("pagina", "abc").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("AnaA Torres")))
				.andExpect(content().string(not(containsString("AnaY Torres"))));
	}

	@Test
	void laPantallaSinContactosAvisaQueNoHay() throws Exception {
		mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No se encontraron contactos")));
	}

	@Test
	void laListaNoCargaNiMuestraLosTelefonos() throws Exception {
		crearVarios(1);

		mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("987654321"))))
				.andExpect(content().string(not(containsString("987 654 321"))));
	}

	// Tipo de contacto (T-07, RF-19)

	@Test
	void cadaFilaDeLaListaLlevaElTipoDelContacto() {
		Long cliente = crear("Ana", "Aguilar", null, "CLIENTE");
		Long proveedor = crear("Beto", "Benites", null, "PROVEEDOR");
		Long ambos = crear("Carla", "Castro", null, "AMBOS");

		assertThat(servicio.listar("0").contactos()).extracting(c -> c.id(), c -> c.tipo())
				.containsExactly(
						org.assertj.core.api.Assertions.tuple(cliente, TipoContacto.CLIENTE),
						org.assertj.core.api.Assertions.tuple(proveedor, TipoContacto.PROVEEDOR),
						org.assertj.core.api.Assertions.tuple(ambos, TipoContacto.AMBOS));
	}

	@Test
	void laPantallaMuestraLaColumnaTipoYLaEtiquetaDeCadaFila() throws Exception {
		crear("Ana", "Aguilar", null, "CLIENTE");
		crear("Beto", "Benites", null, "PROVEEDOR");
		crear("Carla", "Castro", null, "AMBOS");

		String completa = mvc.perform(get("/contactos").with(CON_SESION))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(completa).contains(">Tipo<");
		// solo el cuerpo de la tabla: el selector del buscador también tiene las palabras Cliente y Proveedor
		String pagina = completa.substring(completa.indexOf("<tbody"));
		// cada etiqueta sale en la fila de su contacto, en el orden de la lista
		assertThat(pagina.indexOf("Ana Aguilar")).isLessThan(pagina.indexOf(">Cliente<"));
		assertThat(pagina.indexOf(">Cliente<")).isLessThan(pagina.indexOf("Beto Benites"));
		assertThat(pagina.indexOf("Beto Benites")).isLessThan(pagina.indexOf(">Proveedor<"));
		assertThat(pagina.indexOf(">Proveedor<")).isLessThan(pagina.indexOf("Carla Castro"));
		assertThat(pagina.indexOf("Carla Castro")).isLessThan(pagina.indexOf(">Ambos<"));
	}

	@Test
	void elTipoTambienSaleEnLosResultadosDeLaBusqueda() throws Exception {
		crear("Beto", "Benites", null, "PROVEEDOR");

		mvc.perform(get("/contactos").param("q", "benites").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(">Proveedor<")));
		mvc.perform(get("/contactos").param("q", "70000000").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(">Proveedor<")));
	}

	@Test
	void conTipoElOrdenYLaPaginacionDe10En10NoCambian() throws Exception {
		crearVarios(25);
		// el tipo no influye en el orden: Zamora, de Proveedor, sigue al final
		crear("Zoe", "Zamora", null, "PROVEEDOR");

		assertThat(servicio.listar("0").contactos()).hasSize(10);
		assertThat(servicio.listar("2").contactos()).hasSize(6);
		assertThat(servicio.listar("2").contactos()).last()
				.extracting(c -> c.nombreCompleto()).isEqualTo("Zoe Zamora");
		assertThat(servicio.listar("0").totalPaginas()).isEqualTo(3);
	}

	// Ayudas

	/** Nombres como se muestran en la lista, en el orden en que salen. */
	private List<String> nombresDeLaLista() {
		return servicio.listar("0").contactos().stream().map(c -> c.nombreCompleto()).toList();
	}

	/** Crea n contactos con el mismo apellido y primer nombre "AnaA", "AnaB"... para que el orden sea previsible. */
	private void crearVarios(int cantidad) {
		IntStream.range(0, cantidad).forEach(i -> crear("Ana" + (char) ('A' + i), "Torres", null));
	}

	private Long crear(String primerNombre, String apellidoPaterno, String apellidoMaterno) {
		return crear(primerNombre, apellidoPaterno, apellidoMaterno, "CLIENTE");
	}

	private Long crear(String primerNombre, String apellidoPaterno, String apellidoMaterno, String tipo) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre(primerNombre);
		formulario.setApellidoPaterno(apellidoPaterno);
		formulario.setApellidoMaterno(apellidoMaterno);
		formulario.setDni(String.valueOf(siguienteDni++));
		formulario.setTipo(tipo);
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("persona@ejemplo.pe")));
		return servicio.crear(formulario);
	}

}
