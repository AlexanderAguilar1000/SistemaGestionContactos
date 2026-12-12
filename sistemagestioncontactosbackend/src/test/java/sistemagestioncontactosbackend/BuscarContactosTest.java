package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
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
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Búsqueda de contactos por DNI, nombre o apellido (T-27, RF-15). Cada prueba va en una transacción que se
 * deshace al terminar, y empieza con la tabla de contactos vacía. Todos los datos son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BuscarContactosTest {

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

	// Casos válidos

	@Test
	void perezEncuentraAPerezConTilde() {
		crear("Luis", null, "Pérez", null, "01234567");
		crear("Ana", null, "Torres", null, "01234568");

		assertThat(nombresDe("perez")).containsExactly("Luis Pérez");
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "PEREZ", "Pérez", "PÉREZ", "  perez  ", "pe", "rez", "luis perez", "LUIS   PÉREZ" })
	void ignoraMayusculasTildesYEspaciosDeMas(String termino) {
		crear("Luis", null, "Pérez", null, "01234567");

		assertThat(nombresDe(termino)).containsExactly("Luis Pérez");
	}

	@Test
	void encuentraPorCualquierNombreOApellidoYSinEscribirLaTildeNiLaÑ() {
		crear("María", "Elena", "Quispe", "Ñahui", "01234567");

		assertThat(nombresDe("maria")).hasSize(1);
		assertThat(nombresDe("elena")).hasSize(1);
		assertThat(nombresDe("quispe")).hasSize(1);
		assertThat(nombresDe("nahui")).hasSize(1);
		assertThat(nombresDe("ÑAHUI")).hasSize(1);
		assertThat(nombresDe("maria elena")).hasSize(1);
		assertThat(nombresDe("elena quispe ñahui")).hasSize(1);
	}

	@Test
	void unaParteDelDniDeOchoDigitosDaPrefijoYNoEncuentraElFinal() {
		crear("Ana", null, "Torres", null, "01234567");
		crear("Luis", null, "Pérez", null, "99999999");

		assertThat(nombresDe("0123")).containsExactly("Ana Torres");
		assertThat(nombresDe("01234567")).containsExactly("Ana Torres");
		assertThat(nombresDe("9")).containsExactly("Luis Pérez");
		// Es "empieza por", no "contiene": el final del DNI no cuenta
		assertThat(nombresDe("4567")).isEmpty();
	}

	@Test
	void unTerminoVacioONuloMuestraLaListaCompleta() {
		crear("Ana", null, "Torres", null, "01234567");
		crear("Luis", null, "Pérez", null, "01234568");

		assertThat(servicio.buscar(null, "0").total()).isEqualTo(2);
		assertThat(servicio.buscar("", "0").total()).isEqualTo(2);
		assertThat(servicio.buscar("   ", "0").total()).isEqualTo(2);
	}

	@Test
	void unTerminoMasLargoQue50CaracteresSeRecortaA50() {
		crear("Ana", null, "A".repeat(50), null, "01234567");

		// "ana " + 50 letras a: un término de 60 "a" solo coincide si se recorta a 50
		assertThat(nombresDe("a".repeat(60))).hasSize(1);
	}

	@Test
	void conservaElOrdenDeLaListaDentroDeLosResultados() {
		crear("Luis", null, "Zamora", null, "01234567");
		crear("Ana", null, "Zamora", null, "01234568");
		crear("Rosa", null, "Zamora", "Álvarez", "01234569");

		// Sin apellido materno primero, y entre ellos por primer nombre
		assertThat(nombresDe("zamora")).containsExactly("Ana Zamora", "Luis Zamora", "Rosa Zamora Álvarez");
	}

	@Test
	void losResultadosTambienVanDe10En10ConsuPaginaFueraDeRangoYNoValida() {
		IntStream.range(0, 25).forEach(i -> crear("Ana" + (char) ('A' + i), null, "Torres", null, siguienteDniTexto()));
		crear("Luis", null, "Pérez", null, siguienteDniTexto());

		PaginaDeContactos tercera = servicio.buscar("torres", "2");

		assertThat(tercera.total()).isEqualTo(25);
		assertThat(tercera.totalPaginas()).isEqualTo(3);
		assertThat(tercera.contactos()).hasSize(5);
		assertThat(servicio.buscar("torres", "99").numero()).isEqualTo(2);
		assertThat(servicio.buscar("torres", "abc").numero()).isZero();
	}

	// Rechazos

	@Test
	void unTerminoSinCoincidenciasDaUnaPaginaVacia() {
		crear("Ana", null, "Torres", null, "01234567");

		PaginaDeContactos pagina = servicio.buscar("zzzz", "0");

		assertThat(pagina.contactos()).isEmpty();
		assertThat(pagina.total()).isZero();
	}

	/** Los comodines de LIKE se buscan como caracteres normales, no como "cualquier cosa". */
	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "%", "%%", "_", "\\", "pe%z", "p_rez", "a%", "%a", "0%", "01_3", "\\%" })
	void losComodinesNoDevuelvenTodosLosContactos(String termino) {
		crear("Ana", null, "Torres", null, "01234567");
		crear("Luis", null, "Pérez", null, "01234568");

		assertThat(nombresDe(termino)).isEmpty();
	}

	@Test
	void unTerminoConUnComodinSoloEncuentraElTextoLiteral() {
		// Un nombre no puede llevar % ni _, así que ningún contacto debe aparecer
		crear("Ana", null, "Torres", null, "01234567");

		assertThat(nombresDe("tor_es")).isEmpty();
		assertThat(nombresDe("tor%")).isEmpty();
	}

	// Pantalla

	@Test
	void laPantallaMuestraSoloLosQueCoincidenYConservaElTerminoEnElBuscador() throws Exception {
		crear("Luis", null, "Pérez", null, "01234567");
		crear("Ana", null, "Torres", null, "01234568");

		mvc.perform(get("/contactos").param("q", "perez").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Luis Pérez")))
				.andExpect(content().string(not(containsString("Ana Torres"))))
				.andExpect(content().string(containsString("name=\"q\"")))
				.andExpect(content().string(containsString("value=\"perez\"")));
	}

	@Test
	void laPantallaSinCoincidenciasDiceQueNoSeEncontraronContactos() throws Exception {
		crear("Ana", null, "Torres", null, "01234567");

		mvc.perform(get("/contactos").param("q", "zzzz").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No se encontraron contactos")))
				.andExpect(content().string(not(containsString("Ana Torres"))));
	}

	@Test
	void laPantallaConElPorcientoNoMuestraTodosLosContactos() throws Exception {
		crear("Ana", null, "Torres", null, "01234567");

		mvc.perform(get("/contactos").param("q", "%").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No se encontraron contactos")))
				.andExpect(content().string(not(containsString("Ana Torres"))));
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   " })
	void laPantallaConElTerminoVacioMuestraLaListaCompleta(String termino) throws Exception {
		crear("Ana", null, "Torres", null, "01234567");
		crear("Luis", null, "Pérez", null, "01234568");

		mvc.perform(get("/contactos").param("q", termino == null ? new String[0] : new String[] { termino })
						.with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Torres")))
				.andExpect(content().string(containsString("Luis Pérez")));
	}

	@Test
	void laPaginacionConservaElTerminoEnSusEnlaces() throws Exception {
		IntStream.range(0, 25).forEach(i -> crear("Ana" + (char) ('A' + i), null, "Torres", null, siguienteDniTexto()));
		crear("Luis", null, "Pérez", null, siguienteDniTexto());

		mvc.perform(get("/contactos").param("q", "torres").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("25 contactos")))
				.andExpect(content().string(containsString("pagina=1&amp;q=torres")))
				.andExpect(content().string(not(containsString("Luis Pérez"))));

		mvc.perform(get("/contactos").param("q", "torres").param("pagina", "99").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("AnaY Torres")))
				.andExpect(content().string(not(containsString("AnaA Torres"))));
	}

	@Test
	void elTerminoSeEscapaAlMostrarseEnLaPagina() throws Exception {
		mvc.perform(get("/contactos").param("q", "\"><script>alert(1)</script>").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("<script>alert(1)"))));
	}

	@Test
	void laBusquedaNoMuestraTelefonosNiCorreos() throws Exception {
		crear("Ana", null, "Torres", null, "01234567");

		mvc.perform(get("/contactos").param("q", "torres").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("987654321"))))
				.andExpect(content().string(not(containsString("987 654 321"))));
	}

	// Ayudas

	private List<String> nombresDe(String termino) {
		return servicio.buscar(termino, "0").contactos().stream().map(c -> c.nombreCompleto()).toList();
	}

	private String siguienteDniTexto() {
		return String.valueOf(siguienteDni++);
	}

	private void crear(String primerNombre, String segundoNombre, String apellidoPaterno, String apellidoMaterno,
			String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre(primerNombre);
		formulario.setSegundoNombre(segundoNombre);
		formulario.setApellidoPaterno(apellidoPaterno);
		formulario.setApellidoMaterno(apellidoMaterno);
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("persona@ejemplo.pe")));
		servicio.crear(formulario);
	}

}
